package com.rofast.boot.tools;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LockTest {

    @Test
    void getLocalLock_sameKeyReturnsSameInstance() {
        var lock1 = Lock.getLocalLock("test-key");
        var lock2 = Lock.getLocalLock("test-key");
        assertSame(lock1, lock2);
        Lock.clearLocalLock("test-key");
    }

    @Test
    void getLocalLock_differentKeysReturnDifferentInstances() {
        var lock1 = Lock.getLocalLock("key-a");
        var lock2 = Lock.getLocalLock("key-b");
        assertNotSame(lock1, lock2);
        Lock.clearLocalLock("key-a");
        Lock.clearLocalLock("key-b");
    }

    @Test
    void clearLocalLock_removesLock() {
        Lock.getLocalLock("temp-key");
        var removed = Lock.clearLocalLock("temp-key");
        assertNotNull(removed);
        var after = Lock.clearLocalLock("temp-key");
        assertNull(after);
    }

    @Test
    void getLocalLock_canBeUsedAsSynchronizedMonitor() {
        synchronized (Lock.getLocalLock("sync-test")) {
            // 不抛异常即通过
        }
        Lock.clearLocalLock("sync-test");
    }
}
