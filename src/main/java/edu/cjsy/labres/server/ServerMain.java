package edu.cjsy.labres.server;

import edu.cjsy.labres.config.AppContext;
import edu.cjsy.labres.util.AppConfig;
import java.time.Clock;
import java.util.concurrent.CountDownLatch;

/** 服务端程序入口：读取配置并启动 TCP 服务。 */
public final class ServerMain {

    private ServerMain() {
    }

    public static void main(String[] args) throws Exception {
        AppConfig config = AppConfig.load();
        int port = config.serverPort();
        if (args.length > 0) {
            port = Integer.parseInt(args[0]);
        }
        AppContext context = new AppContext(config, Clock.systemDefaultZone());
        LabServer server = new LabServer(port, config, context);
        Runtime.getRuntime().addShutdownHook(new Thread(server::stop, "server-shutdown"));
        server.start();
        System.out.println("实验室设备预约服务端已启动，端口：" + server.getPort());
        System.out.println("按 Ctrl+C 停止服务。");
        new CountDownLatch(1).await();
    }
}
