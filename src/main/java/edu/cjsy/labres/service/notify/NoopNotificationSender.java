package edu.cjsy.labres.service.notify;

/** 空实现：用于单元测试或无需通知的场景。 */
public class NoopNotificationSender implements NotificationSender {

    @Override
    public void send(String recipient, String title, String content) {
        // 有意为空
    }
}
