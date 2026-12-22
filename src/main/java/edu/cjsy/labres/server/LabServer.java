package edu.cjsy.labres.server;

import edu.cjsy.labres.config.AppContext;
import edu.cjsy.labres.service.dto.TaskSummary;
import edu.cjsy.labres.util.AppConfig;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * TCP 服务端：ServerSocket 接收连接，固定大小线程池处理客户端请求，
 * 单线程定时任务周期性处理未签到与逾期预约。传入端口 0 时由系统分配空闲端口（便于测试）。
 */
public class LabServer implements AutoCloseable {

    private static final Logger LOG = Logger.getLogger(LabServer.class.getName());

    private final int requestedPort;
    private final AppConfig config;
    private final AppContext context;
    private final SessionManager sessions = new SessionManager();
    private final RequestRouter router;
    private final AtomicBoolean running = new AtomicBoolean(false);

    private ServerSocket serverSocket;
    private ExecutorService workerPool;
    private ScheduledExecutorService scheduler;
    private Thread acceptThread;
    private volatile int boundPort;

    public LabServer(int port, AppConfig config, AppContext context) {
        this.requestedPort = port;
        this.config = config;
        this.context = context;
        this.router = new RequestRouter(context, sessions);
    }

    public synchronized void start() throws IOException {
        if (running.get()) {
            return;
        }
        serverSocket = new ServerSocket(requestedPort);
        boundPort = serverSocket.getLocalPort();
        running.set(true);

        int poolSize = Math.max(1, config.serverPoolSize());
        AtomicInteger workerIndex = new AtomicInteger(1);
        ThreadFactory workerFactory = runnable -> {
            Thread thread = new Thread(runnable, "rpc-worker-" + workerIndex.getAndIncrement());
            thread.setDaemon(true);
            return thread;
        };
        workerPool = Executors.newFixedThreadPool(poolSize, workerFactory);

        scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "reservation-task-scheduler");
            thread.setDaemon(true);
            return thread;
        });
        long interval = Math.max(1, config.taskIntervalSeconds());
        scheduler.scheduleWithFixedDelay(this::runScheduledTask, interval, interval, TimeUnit.SECONDS);

        acceptThread = new Thread(this::acceptLoop, "lab-server-accept");
        acceptThread.setDaemon(true);
        acceptThread.start();
        LOG.info("服务端已启动，监听端口 " + boundPort + "，线程池大小 " + poolSize);
    }

    private void acceptLoop() {
        while (running.get()) {
            try {
                Socket socket = serverSocket.accept();
                workerPool.submit(new ClientHandler(socket, router));
            } catch (SocketException e) {
                if (running.get()) {
                    LOG.log(Level.WARNING, "接受客户端连接失败", e);
                }
                break;
            } catch (IOException e) {
                if (!running.get()) {
                    break;
                }
                LOG.log(Level.WARNING, "接受客户端连接失败", e);
            }
        }
    }

    private void runScheduledTask() {
        try {
            TaskSummary summary = context.taskService().processDueTasks();
            if (summary.noShowProcessed() > 0 || summary.overdueMarked() > 0) {
                LOG.info("定时任务执行完成：未签到 " + summary.noShowProcessed()
                        + " 条，逾期 " + summary.overdueMarked() + " 条");
            }
        } catch (Throwable t) {
            // 捕获所有异常，避免调度线程因单次异常而终止后续周期执行
            LOG.log(Level.SEVERE, "定时任务执行失败", t);
        }
    }

    public int getPort() {
        return boundPort;
    }

    public SessionManager sessions() {
        return sessions;
    }

    public AppContext context() {
        return context;
    }

    public synchronized void stop() {
        if (!running.compareAndSet(true, false)) {
            return;
        }
        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
        } catch (IOException e) {
            LOG.log(Level.FINE, "关闭 ServerSocket 失败", e);
        }
        if (scheduler != null) {
            scheduler.shutdownNow();
        }
        if (workerPool != null) {
            workerPool.shutdownNow();
        }
        if (acceptThread != null) {
            try {
                acceptThread.join(1500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        sessions.clear();
        LOG.info("服务端已停止");
    }

    @Override
    public void close() {
        stop();
    }
}
