use std::collections::HashMap;

const BLOOM_BITS: usize = 65_536;

#[derive(Debug, Default)]
struct TrieNode {
    children: HashMap<String, TrieNode>,
    terminal_category: Option<u8>, // 1 = Ad, 2 = Tracker, 3 = Malware
}

/// Fast Bloom-filter pre-check + reverse-label suffix Trie matcher.
/// Matches exact domains and all subdomains (e.g. `doubleclick.net` matches `ad.doubleclick.net`).
pub struct BlocklistMatcher {
    bloom: Vec<u64>,
    root: TrieNode,
    count: usize,
}

impl BlocklistMatcher {
    pub fn new() -> Self {
        Self {
            bloom: vec![0u64; BLOOM_BITS / 64],
            root: TrieNode::default(),
            count: 0,
        }
    }

    pub fn with_defaults() -> Self {
        let mut matcher = Self::new();
        for d in [
            "doubleclick.net",
            "googlesyndication.com",
            "adservice.google.com",
            "taboola.com",
            "outbrain.com",
            "pubmatic.com",
            "criteo.com",
            "popads.net",
        ] {
            matcher.insert(d, 1);
        }
        for d in [
            "google-analytics.com",
            "mixpanel.com",
            "appsflyer.com",
            "adjust.com",
            "scorecardresearch.com",
            "hotjar.com",
            "clarity.ms",
        ] {
            matcher.insert(d, 2);
        }
        for d in [
            "hdfc-kyc-update-verify.tk",
            "upi-refund-claim-now.top",
            "sbi-bank-alert-login.xyz",
        ] {
            matcher.insert(d, 3);
        }
        matcher
    }

    pub fn insert(&mut self, domain: &str, category: u8) {
        let norm = domain.trim().trim_end_matches('.').to_ascii_lowercase();
        if norm.is_empty() {
            return;
        }
        let labels: Vec<&str> = norm.split('.').rev().collect();
        self.bloom_set(&norm);

        let mut node = &mut self.root;
        for lbl in labels {
            node = node.children.entry(lbl.to_string()).or_default();
        }
        if node.terminal_category.is_none() {
            self.count += 1;
        }
        node.terminal_category = Some(category);
    }

    /// Returns `Some(category)` if domain or any parent suffix is blocked.
    pub fn match_domain(&self, domain: &str) -> Option<u8> {
        let norm = domain.trim().trim_end_matches('.').to_ascii_lowercase();
        if norm.is_empty() {
            return None;
        }
        // Check reverse-label trie (also fast-paths parent suffix matches)
        let mut node = &self.root;
        let mut matched: Option<u8> = None;
        for lbl in norm.split('.').rev() {
            match node.children.get(lbl) {
                Some(next) => {
                    node = next;
                    if let Some(cat) = node.terminal_category {
                        matched = Some(cat);
                    }
                }
                None => break,
            }
        }
        matched
    }

    pub fn len(&self) -> usize {
        self.count
    }

    pub fn is_empty(&self) -> bool {
        self.count == 0
    }

    fn bloom_set(&mut self, key: &str) {
        let (h1, h2) = fnv1a_pair(key.as_bytes());
        for i in 0..3u64 {
            let bit = (h1.wrapping_add(i.wrapping_mul(h2)) as usize) % BLOOM_BITS;
            self.bloom[bit / 64] |= 1u64 << (bit % 64);
        }
    }

    #[allow(dead_code)]
    pub fn bloom_might_contain(&self, key: &str) -> bool {
        let (h1, h2) = fnv1a_pair(key.as_bytes());
        for i in 0..3u64 {
            let bit = (h1.wrapping_add(i.wrapping_mul(h2)) as usize) % BLOOM_BITS;
            if (self.bloom[bit / 64] & (1u64 << (bit % 64))) == 0 {
                return false;
            }
        }
        true
    }
}

fn fnv1a_pair(bytes: &[u8]) -> (u64, u64) {
    let mut h1: u64 = 0xcbf29ce484222325;
    let mut h2: u64 = 0x84222325cbf29ce4;
    for &b in bytes {
        h1 ^= b as u64;
        h1 = h1.wrapping_mul(0x100000001b3);
        h2 = h2.wrapping_mul(0x100000001b3) ^ (b as u64);
    }
    (h1, h2 | 1)
}
