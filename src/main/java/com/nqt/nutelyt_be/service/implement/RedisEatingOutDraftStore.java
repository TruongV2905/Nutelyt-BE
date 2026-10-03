package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.service.interfaces.IEatingOutDraftStore;
import com.nqt.nutelyt_be.utils.NutritionSnapshotCodec;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class RedisEatingOutDraftStore implements IEatingOutDraftStore {
    private static final String KEY_PREFIX = "eating-out-draft:";

    private final StringRedisTemplate redis;
    private final NutritionSnapshotCodec codec;

    @Override
    public void save(UUID userId, UUID draftId, Draft draft) {
        Duration ttl = Duration.between(Instant.now(), draft.expiresAt());
        if (ttl.isNegative() || ttl.isZero())
            throw new GlobalException(ErrorCode.CONFLICT, "Eating-out draft has expired");
        try {
            redis.opsForValue().set(key(userId, draftId), codec.write(draft), ttl);
        } catch (DataAccessException ex) {
            throw new GlobalException(ErrorCode.SERVICE_UNAVAILABLE, "Eating-out draft storage is unavailable");
        }
    }

    @Override
    public Draft get(UUID userId, UUID draftId) {
        try {
            String value = redis.opsForValue().get(key(userId, draftId));
            if (value == null) throw new GlobalException(ErrorCode.NOT_FOUND, "Eating-out draft was not found or has expired");
            Draft draft = codec.read(value, Draft.class);
            if (!draft.expiresAt().isAfter(Instant.now())) {
                redis.delete(key(userId, draftId));
                throw new GlobalException(ErrorCode.NOT_FOUND, "Eating-out draft was not found or has expired");
            }
            return draft;
        } catch (GlobalException ex) {
            throw ex;
        } catch (DataAccessException ex) {
            throw new GlobalException(ErrorCode.SERVICE_UNAVAILABLE, "Eating-out draft storage is unavailable");
        }
    }

    @Override
    public void delete(UUID userId, UUID draftId) {
        try {
            redis.delete(key(userId, draftId));
        } catch (DataAccessException ex) {
            // Persistence already succeeded before cleanup. The TTL remains the safe fallback.
            log.warn("Could not delete completed eating-out draft id={}; it will expire by TTL", draftId, ex);
        }
    }

    private String key(UUID userId, UUID draftId) {
        return KEY_PREFIX + userId + ":" + draftId;
    }
}
