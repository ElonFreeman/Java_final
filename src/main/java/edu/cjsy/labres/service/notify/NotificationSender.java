package edu.cjsy.labres.service.notify;

/** 业务通知接口：预约成功、取消、扣分等事件的通知出口，便于替换为站内信或消息队列实现。 */
public interface NotificationSender {

    /**
     * @param recipient 接收人展示名（如“张浩(student01)”）
     * @param title     通知标题
     * @param content   通知内容
     */
    void send(String recipient, String title, String content);
}
