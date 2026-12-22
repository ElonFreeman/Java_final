package edu.cjsy.labres.server;

import com.google.gson.JsonParseException;
import edu.cjsy.labres.protocol.JsonUtil;
import edu.cjsy.labres.protocol.Request;
import edu.cjsy.labres.protocol.Response;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.logging.Level;
import java.util.logging.Logger;

/** 连接处理任务：每个客户端连接由线程池中的一个线程执行，按行读写 JSON 协议。 */
public class ClientHandler implements Runnable {

    private static final Logger LOG = Logger.getLogger(ClientHandler.class.getName());

    private final Socket socket;
    private final RequestRouter router;

    public ClientHandler(Socket socket, RequestRouter router) {
        this.socket = socket;
        this.router = router;
    }

    @Override
    public void run() {
        try (Socket client = socket;
             BufferedReader in = new BufferedReader(
                     new InputStreamReader(client.getInputStream(), StandardCharsets.UTF_8));
             BufferedWriter out = new BufferedWriter(
                     new OutputStreamWriter(client.getOutputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = in.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }
                Response response;
                try {
                    Request request = JsonUtil.gson().fromJson(line, Request.class);
                    response = router.handle(request);
                } catch (JsonParseException e) {
                    response = Response.error("BAD_REQUEST", "请求不是合法的 JSON");
                }
                out.write(JsonUtil.gson().toJson(response));
                out.newLine();
                out.flush();
            }
        } catch (IOException e) {
            LOG.log(Level.FINE, "客户端连接异常关闭：" + e.getMessage());
        }
    }
}
