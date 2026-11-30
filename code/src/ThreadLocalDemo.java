/**
 * ThreadLocal 示例：线程隔离 + InheritableThreadLocal 父子传递。
 * 运行：java -Dfile.encoding=UTF-8 code/src/ThreadLocalDemo.java
 */
public class ThreadLocalDemo {

    // 每个线程持有独立副本
    static final ThreadLocal<String> CONTEXT = new ThreadLocal<>();
    // 可被子线程继承父线程的值
    static final InheritableThreadLocal<String> INHERITED = new InheritableThreadLocal<>();

    static void print(String tag) {
        StringBuilder sb = new StringBuilder();
        sb.append('[').append(tag);
        for (int i = tag.length(); i < 14; i++) sb.append(' ');
        sb.append("] thread=").append(Thread.currentThread().getName());
        sb.append(" ThreadLocal=").append(CONTEXT.get());
        sb.append(" Inheritable=").append(INHERITED.get());
        System.out.println(sb);
    }

    public static void main(String[] args) throws Exception {
        System.out.println("===== ThreadLocal 线程隔离 =====");
        CONTEXT.set("main-value");
        INHERITED.set("inherited-from-main");
        print("主线程");

        Runnable child = () -> {
            CONTEXT.set("child-value");   // 子线程设置自己的副本
            print("子线程(设置后)");
        };
        Thread t = new Thread(child, "child-1");
        t.start();
        t.join();
        print("主线程(子线程改后)");       // 仍是 main-value，互不影响

        System.out.println("\n===== InheritableThreadLocal 父子传递 =====");
        Thread child2 = new Thread(() -> {
            print("子线程(继承)");
        }, "child-2");
        child2.start();
        child2.join();

        System.out.println("\n===== 用完必须 remove()，防止内存泄漏 =====");
        System.out.println("remove 前 = " + CONTEXT.get());
        CONTEXT.remove();
        System.out.println("remove 后 = " + CONTEXT.get());
    }
}
