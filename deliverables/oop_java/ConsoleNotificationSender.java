package edu.cjsy.labres.service.notify;

/** 控制台通知实现：在服务端控制台输出业务事件。 */
public class ConsoleNotificationSender implements NotificationSender {

    @Override
    public void send(String recipient, String title, String content) {
        System.out.println("[通知] " + recipient + " | " + title + "：" + content);
    }
}
