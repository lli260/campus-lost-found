package util;

import javax.swing.SwingWorker;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * 界面异步工具（对应 BUG-09）：
 * 所有数据库 I/O 都放到后台线程执行，结果回到事件线程（EDT）再更新组件，
 * 避免数据库变慢时整个窗口冻结。
 *
 * 典型用法：
 * <pre>
 *   long ticket = seq.next();
 *   Async.run(() -&gt; dao.search(...),
 *             list -&gt; { if (!seq.current(ticket)) return;  // 丢弃过期结果
 *                       render(list); },
 *             this::showError);
 * </pre>
 */
public final class Async {

    private Async() { }

    /** 允许抛出受检异常的后台任务 */
    public interface Work<T> {
        T run() throws Exception;
    }

    /** 后台执行 work，done 在 EDT 上回调；出错时回调 onError（同样在 EDT 上） */
    public static <T> void run(Work<T> work, Consumer<T> onSuccess, Consumer<Throwable> onError) {
        new SwingWorker<T, Void>() {
            @Override protected T doInBackground() throws Exception {
                return work.run();
            }

            @Override protected void done() {
                try {
                    onSuccess.accept(get());
                } catch (ExecutionException ex) {
                    Throwable cause = ex.getCause() == null ? ex : ex.getCause();
                    if (onError != null) onError.accept(cause);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    if (onError != null) onError.accept(ex);
                } catch (RuntimeException ex) {
                    if (onError != null) onError.accept(ex); else throw ex;
                }
            }
        }.execute();
    }

    /** 无返回值的后台任务 */
    public static void runVoid(Work<Void> work, Runnable onSuccess, Consumer<Throwable> onError) {
        run(work, v -> onSuccess.run(), onError);
    }

    /**
     * 请求序号守卫：防止较慢的旧查询结果覆盖较新的筛选结果。
     * 每次发起请求先 next() 拿到票号，结果回来后用 current(ticket) 判断是否仍然最新。
     */
    public static final class Seq {
        private final AtomicLong seq = new AtomicLong();

        public long next() { return seq.incrementAndGet(); }

        public boolean current(long ticket) { return seq.get() == ticket; }
    }
}
