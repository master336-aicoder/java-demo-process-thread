import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.RecursiveTask;
import java.util.stream.LongStream;

/**
 * ForkJoinPool 工作窃取示例：RecursiveTask 分治求和 vs 串行 vs 并行流。
 * 运行：java -Dfile.encoding=UTF-8 code/src/ForkJoinDemo.java
 */
public class ForkJoinDemo {

    /** 分治任务：计算 [start,end) 区间累加，超过阈值则拆分 */
    static class SumTask extends RecursiveTask<Long> {
        static final int THRESHOLD = 10_000;
        final long[] arr;
        final int start, end;
        SumTask(long[] arr, int start, int end) {
            this.arr = arr; this.start = start; this.end = end;
        }
        @Override
        protected Long compute() {
            if (end - start <= THRESHOLD) {          // 足够小：直接算
                long sum = 0;
                for (int i = start; i < end; i++) sum += arr[i];
                return sum;
            }
            int mid = (start + end) >>> 1;
            SumTask left = new SumTask(arr, start, mid);
            SumTask right = new SumTask(arr, mid, end);
            left.fork();                              // 左子任务异步执行（可被其他线程窃取）
            long rightResult = right.compute();       // 当前线程自己算右半
            long leftResult = left.join();            // 等待左半结果
            return leftResult + rightResult;
        }
    }

    public static void main(String[] args) throws Exception {
        int n = 5_000_000;
        long[] arr = LongStream.rangeClosed(1, n).toArray();
        long expected = (long) n * (n + 1) / 2;

        System.out.println("===== ForkJoinPool 分治求和 n=" + n + " =====\n");

        // 1. 串行
        long t0 = System.nanoTime();
        long serial = 0;
        for (long v : arr) serial += v;
        long tSerial = System.nanoTime() - t0;

        // 2. ForkJoinPool（指定并行度 4）
        ForkJoinPool pool = new ForkJoinPool(4);
        long t1 = System.nanoTime();
        long fj = pool.invoke(new SumTask(arr, 0, arr.length));
        long tFj = System.nanoTime() - t1;
        pool.shutdown();

        // 3. 并行流（底层也是公共 ForkJoinPool）
        long t2 = System.nanoTime();
        long ps = java.util.Arrays.stream(arr).parallel().sum();
        long tPs = System.nanoTime() - t2;

        System.out.println("期望值         = " + expected);
        System.out.println("串行求和       = " + serial + "  耗时 " + (tSerial / 1_000_000) + " ms");
        System.out.println("ForkJoinPool   = " + fj + "  耗时 " + (tFj / 1_000_000) + " ms");
        System.out.println("并行流 sum()   = " + ps + "  耗时 " + (tPs / 1_000_000) + " ms");
        System.out.println("\n正确性校验: 串行=" + (serial == expected)
                + " ForkJoin=" + (fj == expected) + " 并行流=" + (ps == expected));
        System.out.println("公共 ForkJoinPool 并行度 = " + ForkJoinPool.getCommonPoolParallelism());
    }
}
