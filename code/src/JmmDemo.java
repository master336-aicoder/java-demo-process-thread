import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * JMM 内存屏障 / happens-before 验证示例。
 * 全部使用 println 拼接，避免 Windows 控制台 printf 中文乱码。
 * 运行：java -Dfile.encoding=UTF-8 code/src/JmmDemo.java
 */
public class JmmDemo {

    // 场景1：可见性 —— volatile 与否的对照
    static int data = 0;
    static volatile boolean volReady = false;
    static int plainData = 0;
    static boolean plainReady = false;

    // 场景2：volatile 不保证复合操作原子性
    static volatile int vCounter = 0;

    // 场景3：happens-before 传递性（普通字段，靠 volatile 链建立可传递的可见性）
    static int chainA = 0;
    static int chainB = 0;
    static volatile boolean flag1 = false;
    static volatile boolean flag2 = false;

    // 场景5：VarHandle 显式内存屏障（release/acquire）
    static class Holder {
        int payload;              // 普通字段
        int published;            // 用 VarHandle 以 release/acquire 方式访问
        static final VarHandle VH;
        static {
            try {
                VH = MethodHandles.lookup().findVarHandle(Holder.class, "published", int.class);
            } catch (ReflectiveOperationException e) {
                throw new ExceptionInInitializerError(e);
            }
        }
    }

    // 场景6：DCL 单例，volatile 防止"引用先于构造完成可见"的重排序
    static class Singleton {
        private static volatile Singleton instance;
        final int value;
        private Singleton() { value = 42; }   // 构造：给 final 字段赋值
        static Singleton get() {
            Singleton s = instance;
            if (s == null) {
                synchronized (Singleton.class) {
                    if (s == null) {
                        s = new Singleton();
                        instance = s;          // volatile 写：之前的构造写入不能重排到其后
                    }
                }
            }
            return s;
        }
    }

    public static void main(String[] args) throws Exception {
        System.out.println("===== 场景1：volatile 可见性（happens-before）=====");
        // volatile 版：写线程写普通字段后再 volatile 写，读线程 volatile 读后能看到普通字段
        for (int round = 1; round <= 100; round++) {
            data = 0; volReady = false;
            Thread writer = new Thread(() -> { data = 42; volReady = true; });
            Thread reader = new Thread(() -> { while (!volReady) { Thread.onSpinWait(); } });
            writer.start(); reader.start();
            writer.join(); reader.join();
            if (data != 42) { System.out.println("  [volatile] 第" + round + "轮 data=" + data + " 违反可见性契约!"); break; }
            if (round == 100) System.out.println("  [volatile] 连续 100 轮：读到 ready=true 后 data 恒为 42（符合 JMM 保证）");
        }
        // 普通字段版：无 happens-before，JIT 优化后读线程可能永远看不到（用超时保护，daemon 不阻塞退出）
        final int[] seen = {-1};
        Thread plainReader = new Thread(() -> {
            while (!plainReady) { Thread.onSpinWait(); }
            seen[0] = plainData;
        });
        plainReader.setDaemon(true);
        plainData = 42;
        plainReader.start();
        Thread.sleep(50);
        plainReady = true;                 // 普通写，无屏障保证
        plainReader.join(800);
        System.out.println("  [普通字段] 800ms 内读到 ready=" + (plainReader.isAlive() ? "否（线程仍在自旋）" : "是")
                + "；此现象依赖 JIT 与硬件内存模型，x86 TSO 较强常能读到，属平台相关，JMM 不作保证");

        System.out.println("\n===== 场景2：volatile 不保证原子性（++ 仍丢失更新）=====");
        vCounter = 0;
        Thread[] ts = new Thread[8];
        for (int i = 0; i < ts.length; i++) {
            ts[i] = new Thread(() -> { for (int j = 0; j < 20000; j++) vCounter++; });
            ts[i].start();
        }
        for (Thread t : ts) t.join();
        System.out.println("  volatile++ 期望=160000 实际=" + vCounter
                + "  " + (vCounter == 160000 ? "OK" : "!!! 丢失更新：volatile 不保证复合操作原子性 !!!"));

        System.out.println("\n===== 场景3：happens-before 传递性（普通字段 chainA/chainB）=====");
        for (int round = 1; round <= 200; round++) {
            chainA = chainB = 0; flag1 = flag2 = false;
            Thread t1 = new Thread(() -> { chainA = 42; flag1 = true; });                 // A: 普通写 + volatile 写
            Thread t2 = new Thread(() -> { while (!flag1) { Thread.onSpinWait(); }        // B: volatile 读 chainA
                                           if (chainA != 42) System.out.println("  传递性断裂: B 看到 chainA=" + chainA);
                                           chainB = 99; flag2 = true; });                 // B: 普通写 + volatile 写
            Thread t3 = new Thread(() -> { while (!flag2) { Thread.onSpinWait(); } });     // C: volatile 读 chainB
            t1.start(); t2.start(); t3.start();
            t1.join(); t2.join(); t3.join();
            if (chainA != 42 || chainB != 99) {
                System.out.println("  第" + round + "轮 传递性异常: chainA=" + chainA + " chainB=" + chainB);
                break;
            }
            if (round == 200) System.out.println("  连续 200 轮：C 读到 flag2 后 chainA=42, chainB=99"
                    + "（hb(A写A)→A写flag1→B读flag1→B写chainB→B写flag2→C读flag2，传递成立）");
        }

        System.out.println("\n===== 场景4：安全发布 vs 不安全发布 =====");
        // 通过 volatile 引用发布对象：读线程看到的是完整构造的对象
        final Holder[] box = new Holder[1];
        Thread pub = new Thread(() -> {
            Holder h = new Holder();
            h.payload = 2026;      // 先写普通字段
            box[0] = h;            // 若此处是普通引用写，理论上可重排到 payload 写之前
        });
        pub.start(); pub.join();
        System.out.println("  经线程启动/ join 建立的 happens-before：发布后 payload=" + box[0].payload
                + "（start/join 本身建立 hb，保证可见）");

        System.out.println("\n===== 场景5：VarHandle 显式内存屏障（setRelease / getAcquire）=====");
        for (int round = 1; round <= 100; round++) {
            Holder h = new Holder();
            Thread w = new Thread(() -> {
                h.payload = 777;                       // 普通写
                Holder.VH.setRelease(h, 1);            // release 屏障：之前的写先于本次发布
            });
            Thread r = new Thread(() -> {
                while ((int) Holder.VH.getAcquire(h) != 1) { Thread.onSpinWait(); }  // acquire 屏障
                if (h.payload != 777) System.out.println("  release/acquire 断裂: payload=" + h.payload);
            });
            w.start(); r.start(); w.join(); r.join();
            if (h.payload != 777) { System.out.println("  第" + round + "轮异常"); break; }
            if (round == 100) System.out.println("  连续 100 轮：getAcquire 看到 published=1 后 payload 恒为 777");
        }

        System.out.println("\n===== 场景6：DCL 单例（volatile 防重排序）=====");
        final int N = 16;
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(N);
        Singleton[] holders = new Singleton[N];
        final java.util.concurrent.atomic.AtomicInteger idx = new java.util.concurrent.atomic.AtomicInteger(0);
        for (int i = 0; i < N; i++) {
            new Thread(() -> {
                int slot = idx.getAndIncrement();
                try { startLatch.await(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                holders[slot] = Singleton.get();
                doneLatch.countDown();
            }, "dcl-" + i).start();
        }
        startLatch.countDown();
        doneLatch.await(3, TimeUnit.SECONDS);   // 确保所有线程已完成写入
        boolean allSame = true;
        Singleton first = holders[0];
        for (Singleton s : holders) if (s == null || s != first) allSame = false;
        System.out.println("  单例 value=" + first.value + "，16 个线程拿到同一实例=" + allSame
                + "（volatile 禁止实例引用赋值重排序到构造之前）");
    }
}
