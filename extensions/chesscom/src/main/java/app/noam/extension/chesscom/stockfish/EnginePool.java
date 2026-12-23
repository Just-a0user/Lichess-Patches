package app.noam.extension.chesscom.stockfish;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Several engines side by side on the positions of games. Each takes a run of neighbouring positions, which keeps
 * what it remembers useful, and smaller runs towards the end of a game; when a game has nothing left to give out,
 * the engines go on with the next one, so none waits for the slowest. An engine that dies is started again and its
 * position given out anew. Plain Java, no Android types.
 *
 * @param <R> what a search returns
 */
public final class EnginePool<R> {
    /** How often the caller's thread looks after everything, while working and in a pause. */
    private static final long TICK_MS = 100, PAUSE_TICK_MS = 1_000;
    /** An engine with nothing to do gives its memory back after this. */
    private static final long IDLE_MS = 15_000;
    /** How long engines get to stop by themselves at the end. */
    private static final long LEAVE_MS = 5_000;
    private static final int MAX_BLOCK = 8;
    /** Games worked on at the same time. */
    private static final int WINDOW = 2;
    /** So many engines may fail on one position before its game is given up, and one engine in a row before it stays off. */
    private static final int MAX_FAILURES = 3;

    /** One engine; all but {@link #stop()} is called on the engine's own thread. */
    public interface Worker<R> {
        /** Starts the engine, also again after it failed. */
        boolean start();

        /** The next positions are from another game. */
        void newGame();

        /** Null when the engine failed; {@code second} for a second look asked for with {@link Task#again}. */
        R search(Task<R> task, int position, boolean second);

        /** Ends the running search early. */
        void stop();

        void quit();
    }

    /** One game: the positions {@code from} to {@code to} (not included) are searched, in any order. */
    public abstract static class Task<R> {
        private final Deque<int[]> free = new ArrayDeque<>();
        private final Deque<Integer> second = new ArrayDeque<>();
        /** Positions an engine failed on, for the others. */
        private final List<Job<R>> failures = new ArrayList<>();
        private int open, found;
        private boolean failed;

        protected Task(int from, int to) {
            open = Math.max(0, to - from);
            found = Math.min(from, to);
            if (open > 0) free.add(new int[]{from, to});
        }

        /** A result, one at a time but on any thread; may call {@link #again}. */
        protected abstract void found(int position, boolean second, R result);

        /** Asks for a second look at a position; only from {@link #found}. */
        protected final void again(int position) {
            second.add(position);
            open++;
        }

        /** Whether engine after engine failed on it, so its results are not complete. */
        public final boolean failed() {
            return failed;
        }

        private int left() {
            int left = 0;
            for (int[] run : free) left += run[1] - run[0];
            return left;
        }
    }

    /** The caller's side; every method is called on the thread that called {@link #run}, except {@link #next}. */
    public interface Control<R> {
        /** The next game, or null after the last one. Called on any thread, one at a time. */
        Task<R> next();

        /** How many engines may search now: 0 is a pause, below 0 the end. Asked about ten times a second. */
        int allowed();

        /** Positions done of the oldest unfinished game. */
        void progress(Task<R> task, int found);

        /** A finished or given up game, in the order {@link #next} gave them. */
        void done(Task<R> task);
    }

    /** How a run ended: with every game, told to, or without a working engine. */
    public enum End { FINISHED, STOPPED, NO_START, FAILED }

    private final Object lock = new Object();
    /** In place of a position: nothing to do for a while, so the engine is ended until there is. */
    private final Job<R> rest = new Job<>(null, 0, false);
    private final List<Slot> slots = new ArrayList<>();
    private final Deque<Task<R>> tasks = new ArrayDeque<>();
    private Control<R> control;
    private boolean exhausted, ending, worked;
    private int allowed, alive, failuresInRow;
    private End end = End.FINISHED;
    private Throwable problem;

    public EnginePool(List<? extends Worker<R>> workers) {
        for (Worker<R> worker : workers) slots.add(new Slot(slots.size(), worker));
    }

    /** Works until everything is done or {@code control} ends it; a pool runs once. */
    public End run(Control<R> control) {
        this.control = control;
        try {
            allowed = control.allowed();
            if (allowed < 0) return End.STOPPED;
            alive = slots.size();
            for (Slot slot : slots) slot.start();
            while (true) {
                int now = control.allowed();
                Task<R> done = null, oldest;
                int found;
                synchronized (lock) {
                    if (now < 0 && !ending) finish(End.STOPPED);
                    if (now != allowed) {
                        allowed = now;
                        lock.notifyAll();
                    }
                    if (allowed <= 0 || ending) stopSearches();
                    oldest = tasks.peek();
                    if (oldest != null && oldest.open == 0) {
                        done = tasks.poll();
                        lock.notifyAll();
                    } else if (ending) {
                        break;
                    } else if (exhausted && oldest == null) {
                        finish(End.FINISHED);
                        break;
                    }
                    found = oldest == null ? 0 : oldest.found;
                }
                if (done != null) {
                    control.done(done);
                    continue;
                }
                if (oldest != null && allowed > 0) control.progress(oldest, found);
                synchronized (lock) {
                    if (!ending && (oldest == null || oldest.open > 0)) lock.wait(allowed > 0 ? TICK_MS : PAUSE_TICK_MS);
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            end = End.STOPPED;
        } finally {
            leave();
        }
        return end;
    }

    /** What went wrong in the caller's code while the engines ran, for the log, or null. */
    public Throwable problem() {
        synchronized (lock) {
            return problem;
        }
    }

    private void finish(End how) {
        if (ending) return;
        end = how;
        ending = true;
        lock.notifyAll();
    }

    /** Asked for again on every tick, because a stop just before a search starts goes unheard. */
    private void stopSearches() {
        for (Slot slot : slots) {
            if (slot.searching) {
                slot.stopped = true;
                slot.worker.stop();
            }
        }
    }

    /** Every engine is gone when this returns, whatever happened. */
    private void leave() {
        boolean interrupted = false;
        long until = System.nanoTime() + LEAVE_MS * 1_000_000L;
        synchronized (lock) {
            ending = true;
            lock.notifyAll();
        }
        // One that is still starting may never answer.
        for (Slot slot : slots) if (slot.starting) slot.worker.quit();
        synchronized (lock) {
            while (alive > 0 && System.nanoTime() < until) {
                stopSearches();
                try {
                    lock.wait(TICK_MS);
                } catch (InterruptedException e) {
                    interrupted = true;
                }
            }
        }
        for (Slot slot : slots) if (!slot.gone) slot.worker.quit();
        if (interrupted) Thread.currentThread().interrupt();
    }

    /** One engine and its thread. */
    private final class Slot extends Thread {
        final int index;
        final Worker<R> worker;
        /** The rest of the run of positions it is at. */
        Task<R> task;
        int next, until;
        boolean ready, searching, stopped, gone;
        volatile boolean starting;
        int failed;

        Slot(int index, Worker<R> worker) {
            super("coach-engine-" + index);
            setDaemon(true);
            this.index = index;
            this.worker = worker;
        }

        @Override
        public void run() {
            try {
                work();
            } catch (Throwable t) {
                synchronized (lock) {
                    problem = t;
                    finish(End.FAILED);
                }
            } finally {
                try {
                    worker.quit();
                } catch (RuntimeException ignored) {
                    // Nothing more to do for it.
                }
                synchronized (lock) {
                    giveBack(this);
                    gone = true;
                    alive--;
                    // At the end of the work they all go; before it, nobody is left to do it.
                    if (alive == 0 && !(exhausted && tasks.isEmpty())) finish(worked ? End.FAILED : End.NO_START);
                    lock.notifyAll();
                }
            }
        }

        private void work() {
            Task<R> last = null;
            Job<R> job;
            while (true) {
                // Started before it takes a position, which others can do while this one says nothing.
                while (!ready) {
                    if (!wanted(this)) return;
                    last = null;
                    ready = started(this, worker.start());
                    if (!ready) worker.quit();
                }
                if ((job = take(this)) == null) return;
                if (job == rest) {
                    ready = false;
                    worker.quit();
                    continue;
                }
                if (job.task != last) worker.newGame();
                last = job.task;
                R result = worker.search(job.task, job.position, job.second);
                if (!found(this, job, result)) {
                    ready = false;
                    worker.quit();
                }
            }
        }
    }

    private static final class Job<R> {
        final Task<R> task;
        final int position;
        final boolean second;
        /** The engines that failed on it, one of them more than once when there is no other. */
        final List<Integer> failed = new ArrayList<>();

        Job(Task<R> task, int position, boolean second) {
            this.task = task;
            this.position = position;
            this.second = second;
        }
    }

    /** Waits until there is work for one more engine; false when it can go. */
    private boolean wanted(Slot slot) {
        synchronized (lock) {
            while (true) {
                if (over(slot)) return false;
                if (rank(slot) < allowed && hasWork(slot)) return slot.starting = true;
                giveBack(slot);
                try {
                    lock.wait();
                } catch (InterruptedException e) {
                    return false;
                }
            }
        }
    }

    private boolean hasWork(Slot slot) {
        if (slot.next < slot.until || !exhausted && tasks.size() < WINDOW) return true;
        for (Task<R> task : tasks) {
            if (!task.second.isEmpty() || !task.free.isEmpty()) return true;
            for (Job<R> job : task.failures) if (fresh(slot, job)) return true;
        }
        return false;
    }

    private boolean over(Slot slot) {
        return ending || slot.failed >= MAX_FAILURES && alive > 1 || exhausted && tasks.isEmpty();
    }

    private boolean started(Slot slot, boolean ready) {
        synchronized (lock) {
            slot.starting = false;
            if (!ready && !ending) {
                slot.failed++;
                failuresInRow++;
                giveBack(slot);
                checkFailures();
            }
            return ready;
        }
    }

    /** Waits for something to search; null when the engine can go. */
    private Job<R> take(Slot slot) {
        long idleSince = System.nanoTime();
        synchronized (lock) {
            while (!over(slot)) {
                if (rank(slot) < allowed) {
                    Job<R> job = pick(slot);
                    if (job != null) {
                        slot.searching = true;
                        slot.stopped = false;
                        return job;
                    }
                    if (over(slot)) break;
                } else {
                    giveBack(slot);
                }
                long idle = IDLE_MS - (System.nanoTime() - idleSince) / 1_000_000L;
                if (idle <= 0) return rest;
                try {
                    lock.wait(idle);
                } catch (InterruptedException e) {
                    return null;
                }
            }
            return null;
        }
    }

    /** The how manieth of the engines still in use it is, so that with some gone the others count. */
    private int rank(Slot slot) {
        int rank = 0;
        for (Slot other : slots) if (other.index < slot.index && !other.gone) rank++;
        return rank;
    }

    private Job<R> pick(Slot slot) {
        while (true) {
            // Second looks first: whoever just found one still remembers the position.
            for (Task<R> task : tasks) if (!task.second.isEmpty()) return new Job<>(task, task.second.poll(), true);
            for (Task<R> task : tasks) {
                for (Job<R> job : task.failures) {
                    if (!fresh(slot, job)) continue;
                    task.failures.remove(job);
                    return job;
                }
            }
            if (slot.next < slot.until) return new Job<>(slot.task, slot.next++, false);
            for (Task<R> task : tasks) {
                int left = task.left();
                if (left == 0) continue;
                int[] run = task.free.peek();
                int size = Math.min(run[1] - run[0], Math.max(1, Math.min(MAX_BLOCK, left / (2 * alive))));
                slot.task = task;
                slot.next = run[0];
                slot.until = run[0] += size;
                if (run[0] == run[1]) task.free.poll();
                break;
            }
            if (slot.next < slot.until) continue;
            if (exhausted || tasks.size() >= WINDOW) return null;
            Task<R> opened = control.next();
            if (opened == null) exhausted = true;
            else tasks.add(opened);
            // The caller's thread may be waiting for a game that had nothing to search, or for the last one.
            lock.notifyAll();
            if (exhausted) return null;
        }
    }

    /** Whether an engine may try a position others failed on: not again itself, as long as there is another. */
    private boolean fresh(Slot slot, Job<R> job) {
        if (!job.failed.contains(slot.index)) return true;
        for (Slot other : slots) {
            if (!other.gone && rank(other) < allowed && !job.failed.contains(other.index)) return false;
        }
        return true;
    }

    /** The positions the engine did not get to. */
    private void giveBack(Slot slot) {
        if (slot.next < slot.until && !slot.task.failed) {
            slot.task.free.addFirst(new int[]{slot.next, slot.until});
            lock.notifyAll();
        }
        slot.next = slot.until;
    }

    /** Hands a result on, or the position back when there is none; false when the engine has to be started anew. */
    private boolean found(Slot slot, Job<R> job, R result) {
        synchronized (lock) {
            slot.searching = false;
            Task<R> task = job.task;
            if (ending || task.failed) return result != null || slot.stopped;
            if (slot.stopped) {
                // Ended early, so what it says is not worth much.
                giveBack(job);
                return true;
            }
            if (result == null) {
                failed(slot, job);
                return false;
            }
            worked = true;
            failuresInRow = slot.failed = 0;
            task.open--;
            if (!job.second) task.found++;
            try {
                task.found(job.position, job.second, result);
            } catch (RuntimeException e) {
                problem = e;
                giveUp(task);
            }
            if (task.open == 0 || !task.second.isEmpty()) lock.notifyAll();
            return true;
        }
    }

    private void giveBack(Job<R> job) {
        if (!job.failed.isEmpty()) job.task.failures.add(job);
        else if (job.second) job.task.second.addFirst(job.position);
        else job.task.free.addFirst(new int[]{job.position, job.position + 1});
        lock.notifyAll();
    }

    private void giveUp(Task<R> task) {
        task.failed = true;
        task.open = 0;
        task.free.clear();
        task.second.clear();
        task.failures.clear();
        for (Slot slot : slots) if (slot.task == task) slot.next = slot.until;
    }

    private void failed(Slot slot, Job<R> job) {
        slot.failed++;
        failuresInRow++;
        job.failed.add(slot.index);
        if (job.failed.size() >= MAX_FAILURES) {
            // It is the position, not the engines: the next game goes on without this one.
            giveUp(job.task);
            for (Slot other : slots) other.failed = 0;
        } else {
            giveBack(slot);
            giveBack(job);
        }
        checkFailures();
    }

    private void checkFailures() {
        // Not one engine got anywhere any more, not even on another game.
        if (failuresInRow >= slots.size() + MAX_FAILURES) finish(worked ? End.FAILED : End.NO_START);
        lock.notifyAll();
    }
}
