package com.tntask.common.tx;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

class AfterCommitTest {

    @AfterEach
    void tearDown() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    static void commit() {
        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
    }

    static void rollback() {
        TransactionSynchronizationManager.getSynchronizations()
                .forEach(s -> s.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));
    }

    @Test
    void run_NoSynchronization_RunsNow() {
        AtomicInteger calls = new AtomicInteger();
        AfterCommit.run(calls::incrementAndGet);
        assertThat(calls.get()).isEqualTo(1);
    }

    @Test
    void run_WithSynchronization_RunsOnlyAfterCommit() {
        TransactionSynchronizationManager.initSynchronization();
        AtomicInteger calls = new AtomicInteger();
        AfterCommit.run(calls::incrementAndGet);
        assertThat(calls.get()).isZero();
        commit();
        assertThat(calls.get()).isEqualTo(1);
    }

    @Test
    void run_Rollback_NeverRuns() {
        TransactionSynchronizationManager.initSynchronization();
        AtomicInteger calls = new AtomicInteger();
        AfterCommit.run(calls::incrementAndGet);
        rollback();
        assertThat(calls.get()).isZero();
    }

    @Test
    void run_ActionThrows_Swallowed() {
        assertThatCode(() -> AfterCommit.run(() -> { throw new IllegalStateException("boom"); }))
                .doesNotThrowAnyException();
        TransactionSynchronizationManager.initSynchronization();
        AfterCommit.run(() -> { throw new IllegalStateException("boom"); });
        assertThatCode(AfterCommitTest::commit).doesNotThrowAnyException();
    }
}
