package com.example.workorder.job;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.workorder.common.OrderStatus;
import com.example.workorder.common.RedisLock;
import com.example.workorder.entity.WorkOrder;
import com.example.workorder.mapper.WorkOrderMapper;
import com.example.workorder.service.WorkOrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 超时工单扫描任务。
 *
 * <p>流程：</p>
 * <ol>
 *     <li>先用 Redis 锁占位：多实例部署时同一时刻只有一个实例在扫；</li>
 *     <li>查出 PENDING 且超过 timeout_at 的工单（每批最多 100 条）；</li>
 *     <li>逐条调用 timeoutClose，里面用「条件更新 status=PENDING」兜底，保证不会重复关；</li>
 *     <li>finally 里用 Lua 脚本释放锁（先比对 token 再删）。</li>
 * </ol>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WorkOrderTimeoutJob {

    private static final String LOCK_KEY = "lock:workorder:timeout-scan";
    private static final int BATCH_SIZE = 100;

    private final WorkOrderMapper orderMapper;
    private final WorkOrderService orderService;
    private final RedisLock redisLock;

    @Scheduled(fixedDelayString = "${workorder.timeout.scan-interval-ms:10000}",
            initialDelayString = "${workorder.timeout.initial-delay-ms:5000}")
    public void scanTimeoutOrders() {
        String token = UUID.randomUUID().toString();
        if (!redisLock.tryLock(LOCK_KEY, token, Duration.ofSeconds(30))) {
            return;
        }
        try {
            List<WorkOrder> expired = orderMapper.selectList(new LambdaQueryWrapper<WorkOrder>()
                    .eq(WorkOrder::getStatus, OrderStatus.PENDING.name())
                    .le(WorkOrder::getTimeoutAt, LocalDateTime.now())
                    .orderByAsc(WorkOrder::getId)
                    .last("limit " + BATCH_SIZE));
            for (WorkOrder order : expired) {
                try {
                    orderService.timeoutClose(order.getId());
                } catch (Exception e) {
                    log.warn("超时关闭工单 {} 失败：{}", order.getId(), e.getMessage());
                }
            }
            if (!expired.isEmpty()) {
                log.info("超时扫描：本轮处理 {} 条超时工单", expired.size());
            }
        } catch (Exception e) {
            log.error("扫描超时工单失败", e);
        } finally {
            redisLock.unlock(LOCK_KEY, token);
        }
    }
}
