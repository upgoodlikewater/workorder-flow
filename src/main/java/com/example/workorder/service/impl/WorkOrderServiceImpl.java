package com.example.workorder.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.workorder.common.BusinessException;
import com.example.workorder.common.OrderPriority;
import com.example.workorder.common.OrderStatus;
import com.example.workorder.dto.WorkOrderCreateDTO;
import com.example.workorder.dto.WorkOrderUpdateDTO;
import com.example.workorder.entity.SysUser;
import com.example.workorder.entity.WorkOrder;
import com.example.workorder.entity.WorkOrderLog;
import com.example.workorder.mapper.SysUserMapper;
import com.example.workorder.mapper.WorkOrderLogMapper;
import com.example.workorder.mapper.WorkOrderMapper;
import com.example.workorder.service.WorkOrderService;
import com.example.workorder.vo.WorkOrderDetailVO;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

/**
 * 工单流转服务实现。
 *
 * <p>核心点：</p>
 * <ul>
 *     <li>创建幂等：X-Request-Id + Redis 占位，重复请求返回同一张工单</li>
 *     <li>状态机：合法性由 {@link OrderStatus#canTransitTo} 判断</li>
 *     <li>并发控制：状态变更用「条件更新（status + version）」，影响 0 行说明被别人改了</li>
 *     <li>流转记录与状态变更在同一个事务里</li>
 *     <li>超时关闭：条件更新 status=PENDING，保证多实例/并发下只关一次</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class WorkOrderServiceImpl implements WorkOrderService {

    private static final String IDEM_KEY_PREFIX = "idem:workorder:create:";
    private static final long IDEM_TTL_MINUTES = 10;
    private static final int DEFAULT_TIMEOUT_MINUTES = 120;

    private final WorkOrderMapper orderMapper;
    private final WorkOrderLogMapper logMapper;
    private final SysUserMapper userMapper;
    private final StringRedisTemplate redisTemplate;

    @Override
    public IPage<WorkOrder> page(int pageNum, int pageSize, String status, String priority, String keyword) {
        Page<WorkOrder> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<WorkOrder> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(status)) {
            checkStatusValue(status);
            wrapper.eq(WorkOrder::getStatus, status);
        }
        if (StringUtils.hasText(priority)) {
            if (!OrderPriority.isValid(priority)) {
                throw new BusinessException("优先级只能是 LOW/MEDIUM/HIGH");
            }
            wrapper.eq(WorkOrder::getPriority, priority);
        }
        if (StringUtils.hasText(keyword)) {
            wrapper.and(q -> q.like(WorkOrder::getTitle, keyword).or().like(WorkOrder::getOrderNo, keyword));
        }
        wrapper.orderByDesc(WorkOrder::getId);
        return orderMapper.selectPage(page, wrapper);
    }

    @Override
    public WorkOrderDetailVO detail(Long id) {
        WorkOrder order = getExistingOrder(id);
        List<WorkOrderLog> logs = logMapper.selectList(new LambdaQueryWrapper<WorkOrderLog>()
                .eq(WorkOrderLog::getOrderId, id)
                .orderByAsc(WorkOrderLog::getId));
        WorkOrderDetailVO vo = new WorkOrderDetailVO();
        vo.setOrder(order);
        vo.setLogs(logs);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public WorkOrder create(WorkOrderCreateDTO dto, String requestId) {
        if (!StringUtils.hasText(requestId)) {
            throw new BusinessException("缺少请求头 X-Request-Id（用于防重复提交）");
        }
        String idemKey = IDEM_KEY_PREFIX + requestId;
        // setIfAbsent 是原子的：谁先抢到谁创建
        Boolean first = redisTemplate.opsForValue()
                .setIfAbsent(idemKey, "PROCESSING", IDEM_TTL_MINUTES, TimeUnit.MINUTES);
        if (!Boolean.TRUE.equals(first)) {
            String saved = redisTemplate.opsForValue().get(idemKey);
            if (saved != null && !"PROCESSING".equals(saved)) {
                // 同一个 requestId 的重复请求：直接返回上次创建的那张工单
                WorkOrder existing = orderMapper.selectById(Long.valueOf(saved));
                if (existing != null) {
                    return existing;
                }
            }
            throw new BusinessException(409, "请求正在处理，请稍后重试");
        }
        try {
            SysUser operator = currentUser();
            String priority = StringUtils.hasText(dto.getPriority())
                    ? dto.getPriority() : OrderPriority.MEDIUM.name();
            if (!OrderPriority.isValid(priority)) {
                throw new BusinessException("优先级只能是 LOW/MEDIUM/HIGH");
            }
            int timeoutMinutes = dto.getTimeoutMinutes() == null
                    ? DEFAULT_TIMEOUT_MINUTES : dto.getTimeoutMinutes();

            WorkOrder order = new WorkOrder();
            order.setOrderNo(generateOrderNo());
            order.setTitle(dto.getTitle());
            order.setContent(dto.getContent() == null ? "" : dto.getContent());
            order.setPriority(priority);
            order.setStatus(OrderStatus.PENDING.name());
            order.setVersion(0);
            order.setTimeoutAt(LocalDateTime.now().plusMinutes(timeoutMinutes));
            order.setCreatedBy(operator.getId());
            order.setCreatedByName(operator.getUsername());
            orderMapper.insert(order);

            insertLog(order.getId(), "CREATE", "", OrderStatus.PENDING.name(), "创建工单",
                    operator.getId(), operator.getUsername());
            // 记住这次请求创建的是哪张工单
            redisTemplate.opsForValue().set(idemKey, String.valueOf(order.getId()),
                    IDEM_TTL_MINUTES, TimeUnit.MINUTES);
            return order;
        } catch (RuntimeException e) {
            // 创建失败：释放幂等键，允许用户重试
            redisTemplate.delete(idemKey);
            throw e;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, WorkOrderUpdateDTO dto) {
        WorkOrder order = getExistingOrder(id);
        if (!OrderStatus.PENDING.name().equals(order.getStatus())
                && !OrderStatus.PROCESSING.name().equals(order.getStatus())) {
            throw new BusinessException("只有待处理/处理中的工单可以修改");
        }
        String priority = StringUtils.hasText(dto.getPriority()) ? dto.getPriority() : order.getPriority();
        if (!OrderPriority.isValid(priority)) {
            throw new BusinessException("优先级只能是 LOW/MEDIUM/HIGH");
        }
        SysUser operator = currentUser();
        int rows = orderMapper.update(null, new LambdaUpdateWrapper<WorkOrder>()
                .eq(WorkOrder::getId, id)
                .eq(WorkOrder::getVersion, order.getVersion())
                .set(WorkOrder::getTitle, dto.getTitle())
                .set(WorkOrder::getContent, dto.getContent() == null ? "" : dto.getContent())
                .set(WorkOrder::getPriority, priority)
                .setSql("version = version + 1"));
        if (rows == 0) {
            throw new BusinessException(409, "工单已被其他人修改，请刷新后重试");
        }
        insertLog(id, "UPDATE", order.getStatus(), order.getStatus(), "修改工单信息",
                operator.getId(), operator.getUsername());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void start(Long id, String remark) {
        transit(id, OrderStatus.PROCESSING, "START", StringUtils.hasText(remark) ? remark : "接单处理");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void resolve(Long id, String remark) {
        transit(id, OrderStatus.RESOLVED, "RESOLVE", StringUtils.hasText(remark) ? remark : "已解决");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void close(Long id, String remark) {
        transit(id, OrderStatus.CLOSED, "CLOSE", StringUtils.hasText(remark) ? remark : "关闭工单");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        WorkOrder order = getExistingOrder(id);
        if (!OrderStatus.CLOSED.name().equals(order.getStatus())) {
            throw new BusinessException("只有已关闭的工单可以删除");
        }
        orderMapper.deleteById(id);
        logMapper.delete(new LambdaQueryWrapper<WorkOrderLog>().eq(WorkOrderLog::getOrderId, id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void timeoutClose(Long id) {
        WorkOrder order = orderMapper.selectById(id);
        if (order == null || !OrderStatus.PENDING.name().equals(order.getStatus())) {
            return;
        }
        // 条件更新：只有仍是 PENDING 的才会被关掉，并发下最多成功一次
        int rows = orderMapper.update(null, new LambdaUpdateWrapper<WorkOrder>()
                .eq(WorkOrder::getId, id)
                .eq(WorkOrder::getStatus, OrderStatus.PENDING.name())
                .set(WorkOrder::getStatus, OrderStatus.CLOSED.name())
                .set(WorkOrder::getClosedAt, LocalDateTime.now())
                .setSql("version = version + 1"));
        if (rows == 1) {
            insertLog(id, "TIMEOUT", OrderStatus.PENDING.name(), OrderStatus.CLOSED.name(),
                    "超时未处理，系统自动关闭", 0L, "系统");
        }
    }

    @Override
    public Map<String, Long> stats() {
        Map<String, Long> stats = new LinkedHashMap<>();
        for (OrderStatus status : OrderStatus.values()) {
            stats.put(status.name(), orderMapper.selectCount(new LambdaQueryWrapper<WorkOrder>()
                    .eq(WorkOrder::getStatus, status.name())));
        }
        stats.put("TOTAL", orderMapper.selectCount(null));
        return stats;
    }

    /**
     * 状态流转的统一入口：校验合法性 → 条件更新（id + version + 当前状态）→ 写流转记录。
     */
    private void transit(Long id, OrderStatus target, String action, String remark) {
        WorkOrder order = getExistingOrder(id);
        OrderStatus current = parseStatus(order.getStatus());
        if (!current.canTransitTo(target)) {
            throw new BusinessException("当前状态「" + current.getLabel() + "」不能变更为「" + target.getLabel() + "」");
        }
        SysUser operator = currentUser();
        LambdaUpdateWrapper<WorkOrder> update = new LambdaUpdateWrapper<WorkOrder>()
                .eq(WorkOrder::getId, id)
                .eq(WorkOrder::getVersion, order.getVersion())
                .eq(WorkOrder::getStatus, current.name())
                .set(WorkOrder::getStatus, target.name())
                .setSql("version = version + 1");
        if (target == OrderStatus.RESOLVED) {
            update.set(WorkOrder::getResolvedAt, LocalDateTime.now());
        }
        if (target == OrderStatus.CLOSED) {
            update.set(WorkOrder::getClosedAt, LocalDateTime.now());
        }
        int rows = orderMapper.update(null, update);
        if (rows == 0) {
            // version 变了或状态被别人改了 → 乐观锁冲突
            throw new BusinessException(409, "工单状态已被其他人修改，请刷新后重试");
        }
        insertLog(id, action, current.name(), target.name(), remark, operator.getId(), operator.getUsername());
    }

    private OrderStatus parseStatus(String status) {
        try {
            return OrderStatus.valueOf(status);
        } catch (Exception e) {
            throw new BusinessException("工单状态数据异常：" + status);
        }
    }

    private void checkStatusValue(String status) {
        parseStatus(status);
    }

    private WorkOrder getExistingOrder(Long id) {
        WorkOrder order = orderMapper.selectById(id);
        if (order == null) {
            throw new BusinessException(404, "工单不存在");
        }
        return order;
    }

    /** 当前登录用户（操作人） */
    private SysUser currentUser() {
        Long userId = StpUtil.getLoginIdAsLong();
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(401, "用户不存在");
        }
        return user;
    }

    private void insertLog(Long orderId, String action, String fromStatus, String toStatus,
                           String remark, Long operatorId, String operatorName) {
        WorkOrderLog log = new WorkOrderLog();
        log.setOrderId(orderId);
        log.setAction(action);
        log.setFromStatus(fromStatus == null ? "" : fromStatus);
        log.setToStatus(toStatus == null ? "" : toStatus);
        log.setRemark(remark == null ? "" : remark);
        log.setOperatorId(operatorId == null ? 0L : operatorId);
        log.setOperatorName(operatorName == null ? "" : operatorName);
        logMapper.insert(log);
    }

    /** 工单号：WO + 时间 + 4 位随机数 */
    private String generateOrderNo() {
        String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        int rand = ThreadLocalRandom.current().nextInt(10000);
        return String.format("WO%s%04d", time, rand);
    }
}
