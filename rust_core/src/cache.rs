use lru::LruCache;
use parking_lot::Mutex;
use std::num::NonZeroUsize;
use std::time::{Duration, Instant};

#[derive(Debug, Clone)]
pub struct CachedDnsEntry {
    pub response_wire: Vec<u8>,
    pub resolver_id: String,
    pub expires_at: Instant,
}

pub struct DnsTtlCache {
    inner: Mutex<LruCache<String, CachedDnsEntry>>,
    hits: std::sync::atomic::AtomicU64,
    misses: std::sync::atomic::AtomicU64,
}

impl DnsTtlCache {
    pub fn new(capacity: usize) -> Self {
        let cap = NonZeroUsize::new(capacity.max(64)).expect("non-zero capacity");
        Self {
            inner: Mutex::new(LruCache::new(cap)),
            hits: std::sync::atomic::AtomicU64::new(0),
            misses: std::sync::atomic::AtomicU64::new(0),
        }
    }

    pub fn get(&self, key: &str, tx_id: [u8; 2]) -> Option<(Vec<u8>, String)> {
        let mut guard = self.inner.lock();
        if let Some(entry) = guard.get(key) {
            if Instant::now() < entry.expires_at {
                self.hits.fetch_add(1, std::sync::atomic::Ordering::Relaxed);
                let mut wire = entry.response_wire.clone();
                if wire.len() >= 2 {
                    wire[0] = tx_id[0];
                    wire[1] = tx_id[1];
                }
                return Some((wire, entry.resolver_id.clone()));
            } else {
                guard.pop(key);
            }
        }
        self.misses.fetch_add(1, std::sync::atomic::Ordering::Relaxed);
        None
    }

    pub fn put(&self, key: String, response_wire: Vec<u8>, resolver_id: String, ttl_secs: u64) {
        let clamped_ttl = ttl_secs.clamp(15, 3600);
        let entry = CachedDnsEntry {
            response_wire,
            resolver_id,
            expires_at: Instant::now() + Duration::from_secs(clamped_ttl),
        };
        self.inner.lock().put(key, entry);
    }

    pub fn stats(&self) -> (u64, u64, usize) {
        let h = self.hits.load(std::sync::atomic::Ordering::Relaxed);
        let m = self.misses.load(std::sync::atomic::Ordering::Relaxed);
        let len = self.inner.lock().len();
        (h, m, len)
    }

    pub fn clear(&self) {
        self.inner.lock().clear();
    }
}
