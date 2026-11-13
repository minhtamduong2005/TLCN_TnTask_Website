package com.tntask.common.base;

import java.util.UUID;

/**
 * Projection cho truy vấn đếm GROUP BY một id (chống N+1 khi dựng danh sách).
 */
public interface IdCountProjection {
    UUID getId();
    long getCount();
}
