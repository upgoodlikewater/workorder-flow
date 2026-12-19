import request from './request'

export const pageOrders = (params) => request.get('/workorders', { params })

export const getOrderStats = () => request.get('/workorders/stats')

export const getOrderDetail = (id) => request.get(`/workorders/${id}`)

/** 创建工单：带 X-Request-Id，同一个 id 重复提交只会创建一次 */
export const createOrder = (data, requestId) =>
  request.post('/workorders', data, { headers: { 'X-Request-Id': requestId } })

export const updateOrder = (id, data) => request.put(`/workorders/${id}`, data)

export const startOrder = (id, remark) =>
  request.post(`/workorders/${id}/start`, remark ? { remark } : {})

export const resolveOrder = (id, remark) =>
  request.post(`/workorders/${id}/resolve`, remark ? { remark } : {})

export const closeOrder = (id, remark) =>
  request.post(`/workorders/${id}/close`, remark ? { remark } : {})

export const deleteOrder = (id) => request.delete(`/workorders/${id}`)
