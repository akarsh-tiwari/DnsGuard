pub mod blocklist;
pub mod cache;
pub mod ewma;
pub mod ffi;
pub mod multiplexer;

#[cfg(test)]
mod tests {
    use super::blocklist::BlocklistMatcher;
    use super::cache::DnsTtlCache;
    use super::ewma::EwmaTracker;

    #[test]
    fn blocklist_matches_subdomains() {
        let matcher = BlocklistMatcher::with_defaults();
        assert_eq!(matcher.match_domain("googleads.g.doubleclick.net"), Some(1));
        assert_eq!(matcher.match_domain("events.mixpanel.com"), Some(2));
        assert_eq!(matcher.match_domain("api.github.com"), None);
    }

    #[test]
    fn ewma_penalizes_timeouts() {
        let mut tracker = EwmaTracker::new(20.0, 0.3);
        tracker.record_latency(18.0);
        let good_score = tracker.rank_score();
        tracker.record_timeout(1500.0);
        assert!(tracker.rank_score() > good_score * 2.0);
    }

    #[test]
    fn cache_rewrites_tx_id() {
        let cache = DnsTtlCache::new(128);
        cache.put("example.com".into(), vec![0x11, 0x22, 0x81, 0x80], "cf".into(), 60);
        let (wire, rid) = cache.get("example.com", [0xAA, 0xBB]).expect("hit");
        assert_eq!(rid, "cf");
        assert_eq!(&wire[0..2], &[0xAA, 0xBB]);
    }
}
