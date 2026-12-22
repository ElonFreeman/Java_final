package edu.cjsy.labres.client;

import edu.cjsy.labres.util.AppConfig;
import java.io.IOException;
import java.net.ConnectException;

/** 客户端程序入口：连接服务端并启动命令行交互。参数可选：host port。 */
public final class ClientMain {

    private ClientMain() {
    }

    public static void main(String[] args) {
        AppConfig config = AppConfig.load();
        String host = args.length > 0 ? args[0] : "127.0.0.1";
        int port = args.length > 1 ? Integer.parseInt(args[1]) : config.serverPort();
        try (ServerConnection connection = new ServerConnection(host, port)) {
            new ConsoleClient(connection, System.in, System.out).run();
        } catch (ConnectException e) {
            System.err.println("无法连接服务端 " + host + ":" + port + "，请先启动服务端。");
        } catch (IOException e) {
            System.err.println("客户端通信异常：" + e.getMessage());
        }
    }
}
