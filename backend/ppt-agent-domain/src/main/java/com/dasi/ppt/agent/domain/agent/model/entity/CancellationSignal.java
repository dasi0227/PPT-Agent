package com.dasi.ppt.agent.domain.agent.model.entity;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CancellationException;

public final class CancellationSignal {

    private final Set<Registration> registrations = new LinkedHashSet<>();
    private volatile boolean cancelled;

    public boolean isCancelled() {
        return cancelled;
    }

    public void throwIfCancelled() {
        if (cancelled || Thread.currentThread().isInterrupted()) {
            throw new CancellationException("用户取消执行");
        }
    }

    public Registration onCancel(Runnable action) {
        Registration registration = new Registration(Objects.requireNonNull(action));
        synchronized (this) {
            if (!cancelled) {
                registrations.add(registration);
                return registration;
            }
        }
        // 已取消时，在登记线程立即执行
        action.run();
        return registration;
    }

    public void cancel() {
        // 1. 在锁内标记取消并取出仍有效的登记
        List<Registration> pending;
        synchronized (this) {
            if (cancelled) return;
            cancelled = true;
            pending = List.copyOf(registrations);
            registrations.clear();
        }

        // 2. 在锁外逐个执行，全部通知后再抛出回调异常
        RuntimeException failure = null;
        for (Registration registration : pending) {
            try {
                registration.action.run();
            } catch (RuntimeException ex) {
                if (failure == null) failure = ex;
                else if (ex != failure) failure.addSuppressed(ex);
            }
        }
        if (failure != null) throw failure;
    }

    public final class Registration implements AutoCloseable {
        private final Runnable action;

        private Registration(Runnable action) {
            this.action = action;
        }

        @Override
        public void close() {
            synchronized (CancellationSignal.this) {
                registrations.remove(this);
            }
        }
    }
}
