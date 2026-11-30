import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * 线程基础示例：创建方式、生命周期状态、join、interrupt、守护线程、优先级。
 * 运行：java -Dfile.encoding=UTF-8 code/src/ThreadBasicsDemo.java
 */
public class ThreadBasicsDemo {

    private static final DateTimeFormatter FMT =
            DateTimeFormatter.ofPattern("HH:mm:ss.SSS");

    /** 统一的调试日志：时间戳 + 线程名 + 消息（用 StringBuilder 拼接避免 Windows 下 printf 编码问题） */
    static void log(String msg) {
        String name = Thread.currentThread().getName();
        StringBuilder sb = new StringBuilder();
        sb.append('[').append(LocalTime.now().format(FMT)).append("] [");
        sb.append(name);
        for (int i = name.length(); i < 22; i++) sb.append(' ');
        sb.append("] ").append(msg);
        System.out.println(sb);
    }

    public static void main(String[] args) throws Exception {
        System.out.println("===== 1. 三种创建线程的方式 =====");
        // 方式一：继承 Thread
        Thread t1 = new Thread(() -> log("方式一：继承 Thread（Lambda 实现 run）"), "T1-extends");
        // 方式二：实现 Runnable
        Runnable task = () -> log("方式二：实现 Runnable");
        Thread t2 = new Thread(task, "T2-runnable");
        // 方式三：实现 Callable + FutureTask（可拿到返回值）
        java.util.concurrent.FutureTask<String> ft = new java.util.concurrent.FutureTask<>(() -> {
            log("方式三：实现 Callable（有返回值）");
            return "call-result";
        });
        Thread t3 = new Thread(ft, "T3-callable");

        t1.start(); t2.start(); t3.start();
        log("子线程返回值 = " + ft.get());   // get() 会阻塞直到 Callable 完成
        t1.join(); t2.join(); t3.join();
        log("三个子线程均已 join 完成");

        System.out.println("\n===== 2. 线程生命周期状态观察 =====");
        Thread worker = new Thread(() -> {
            log("RUNNABLE：正在执行");
            try {
                Thread.sleep(300);           // -> TIMED_WAITING
            } catch (InterruptedException e) {
                log("收到中断信号，退出");
                return;
            }
            log("执行结束");
        }, "state-worker");
        log("start 之前状态 = " + worker.getState());   // NEW
        worker.start();
        Thread.sleep(80);
        log("sleep 中的状态 = " + worker.getState());   // TIMED_WAITING
        worker.join();
        log("join 之后状态 = " + worker.getState());    // TERMINATED

        System.out.println("\n===== 3. interrupt 中断协作 =====");
        Thread interrupted = new Thread(() -> {
            while (!Thread.currentThread().isInterrupted()) {
                try {
                    Thread.sleep(50);
                } catch (InterruptedException e) {
                    log("sleep 被中断，恢复中断标志后退出");
                    Thread.currentThread().interrupt();  // 恢复中断标志
                    break;
                }
            }
        }, "interrupt-worker");
        interrupted.start();
        Thread.sleep(120);
        log("调用 interrupt() 请求中断");
        interrupted.interrupt();
        interrupted.join();
        log("中断线程最终 isInterrupted = " + interrupted.isInterrupted());

        System.out.println("\n===== 4. 守护线程 =====");
        Thread daemon = new Thread(() -> {
            while (true) {
                log("守护线程运行中（JVM 退出时被强制结束）");
                try { Thread.sleep(400); } catch (InterruptedException e) { break; }
            }
        }, "daemon-worker");
        daemon.setDaemon(true);
        daemon.start();
        log("isDaemon = " + daemon.isDaemon());
        Thread.sleep(500);
        log("主线程结束，JVM 将退出（守护线程不会阻止退出）");
    }
}
