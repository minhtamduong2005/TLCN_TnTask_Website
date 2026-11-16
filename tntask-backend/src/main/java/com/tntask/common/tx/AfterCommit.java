package com.tntask.common.tx;

import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Chạy tác dụng phụ (ghi log, đẩy WebSocket, đóng phiên) chỉ sau khi giao dịch của nơi gọi commit.
 * Không có giao dịch thì chạy ngay. Rollback thì không chạy. Lỗi của action chỉ được ghi log,
 * không ném ra (giao dịch đã commit, không được làm hỏng response).
 */
@Slf4j
public final class AfterCommit {

    private AfterCommit() {
    }

    public static void run(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    runSafely(action);
                }
            });
        } else {
            runSafely(action);
        }
    }

    private static void runSafely(Runnable action) {
        try {
            action.run();
        } catch (RuntimeException e) {
            log.warn("Tác dụng phụ sau commit bị lỗi: {}", e.getMessage(), e);
        }
    }
}
