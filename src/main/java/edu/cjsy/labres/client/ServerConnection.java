package edu.cjsy.labres.client;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import edu.cjsy.labres.protocol.JsonUtil;
import edu.cjsy.labres.protocol.Request;
import edu.cjsy.labres.protocol.Response;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * 与服务端通信的连接封装：建立 TCP 长连接，按“一行一个 JSON”收发请求与响应。
 * send 方法加 synchronized，保证同一连接被多线程使用时不会串包。
 */
public class ServerConnection implements AutoCloseable {

    private final Socket socket;
    private final BufferedReader in;
    private final BufferedWriter out;
    private final Gson gson = JsonUtil.gson();

    public ServerConnection(String host, int port) throws IOException {
        this.socket = new Socket();
        this.socket.connect(new InetSocketAddress(host, port), 5000);
        this.in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        this.out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
    }

    public synchronized Response send(String action, String token, Map<String, Object> data) throws IOException {
        JsonObject jsonData = data == null ? null : gson.toJsonTree(data).getAsJsonObject();
        Request request = new Request(action, token, jsonData);
        out.write(gson.toJson(request));
        out.newLine();
        out.flush();
        String line = in.readLine();
        if (line == null) {
            throw new IOException("服务端已断开连接");
        }
        return gson.fromJson(line, Response.class);
    }

    @Override
    public void close() throws IOException {
        socket.close();
    }
}
