use crate::blocklist::BlocklistMatcher;
use crate::cache::DnsTtlCache;
use crate::ewma::EwmaTracker;
use parking_lot::RwLock;
use serde::{Deserialize, Serialize};
use std::collections::HashMap;
use std::sync::Arc;
use std::time::{Duration, Instant};
use tokio::io::{AsyncReadExt, AsyncWriteExt};
use tokio::net::{TcpStream, UdpSocket};
use tokio::time::timeout;
use tokio_rustls::TlsConnector;

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum RoutingMode {
    ParallelRace = 0,
    AiSplitConsensus = 1,
    FailoverChain = 2,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum DnsProtocol {
    Udp,
    DoT,
    DoH,
    DoQ,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ResolverEndpoint {
    pub id: String,
    pub name: String,
    pub endpoint: String,
    pub hostname: String,
    pub protocol: DnsProtocol,
    pub ai_role: String,
    pub enabled: bool,
    pub priority: u8,
}

#[derive(Debug, Clone, Serialize)]
pub struct ResolveOutcome {
    pub wire_response: Vec<u8>,
    pub resolver_id: String,
    pub latency_ms: f64,
    pub cache_hit: bool,
    pub blocked_category: Option<u8>,
    pub consensus_agreed: bool,
}

#[derive(Debug, Clone, Serialize)]
pub struct EngineMetricsSnapshot {
    pub mode: RoutingMode,
    pub cache_hits: u64,
    pub cache_misses: u64,
    pub cache_entries: usize,
    pub blocklist_size: usize,
    pub resolvers: Vec<ResolverMetricRow>,
}

#[derive(Debug, Clone, Serialize)]
pub struct ResolverMetricRow {
    pub id: String,
    pub name: String,
    pub enabled: bool,
    pub ewma_ms: f64,
    pub min_ms: f64,
    pub timeouts: u64,
}

pub struct MultiDnsEngine {
    mode: RwLock<RoutingMode>,
    resolvers: RwLock<Vec<ResolverEndpoint>>,
    ewma: RwLock<HashMap<String, EwmaTracker>>,
    cache: Arc<DnsTtlCache>,
    blocklist: RwLock<BlocklistMatcher>,
    http_client: reqwest::Client,
    timeout_ms: u64,
}

impl MultiDnsEngine {
    pub fn new() -> Self {
        let http_client = reqwest::Client::builder()
            .timeout(Duration::from_millis(2400))
            .pool_max_idle_per_host(4)
            .build()
            .expect("reqwest client");

        let mut engine = Self {
            mode: RwLock::new(RoutingMode::ParallelRace),
            resolvers: RwLock::new(Vec::new()),
            ewma: RwLock::new(HashMap::new()),
            cache: Arc::new(DnsTtlCache::new(2048)),
            blocklist: RwLock::new(BlocklistMatcher::with_defaults()),
            http_client,
            timeout_ms: 1800,
        };

        engine.seed_default_pool();
        engine
    }

    fn seed_default_pool(&mut self) {
        let defaults = vec![
            ResolverEndpoint {
                id: "cf_primary".into(),
                name: "Cloudflare 1.1.1.1".into(),
                endpoint: "https://cloudflare-dns.com/dns-query".into(),
                hostname: "one.one.one.one".into(),
                protocol: DnsProtocol::DoH,
                ai_role: "Speed".into(),
                enabled: true,
                priority: 1,
            },
            ResolverEndpoint {
                id: "adguard_dns".into(),
                name: "AdGuard DNS".into(),
                endpoint: "https://dns.adguard-dns.com/dns-query".into(),
                hostname: "dns.adguard-dns.com".into(),
                protocol: DnsProtocol::DoH,
                ai_role: "AdBlock".into(),
                enabled: true,
                priority: 2,
            },
            ResolverEndpoint {
                id: "quad9_sec".into(),
                name: "Quad9 Security".into(),
                endpoint: "https://dns.quad9.net:5053/dns-query".into(),
                hostname: "dns.quad9.net".into(),
                protocol: DnsProtocol::DoH,
                ai_role: "Banking/Security".into(),
                enabled: true,
                priority: 3,
            },
            ResolverEndpoint {
                id: "controld_p2".into(),
                name: "Control D Free".into(),
                endpoint: "p2.freedns.controld.com:853".into(),
                hostname: "p2.freedns.controld.com".into(),
                protocol: DnsProtocol::DoT,
                ai_role: "Malware/Ads".into(),
                enabled: true,
                priority: 4,
            },
        ];
        for r in defaults {
            self.add_resolver(r);
        }
    }

    pub fn set_mode(&self, mode: RoutingMode) {
        *self.mode.write() = mode;
    }

    pub fn add_resolver(&self, resolver: ResolverEndpoint) {
        let id = resolver.id.clone();
        self.ewma
            .write()
            .entry(id)
            .or_insert_with(|| EwmaTracker::new(28.0, 0.3));
        let mut list = self.resolvers.write();
        if let Some(pos) = list.iter().position(|r| r.id == resolver.id) {
            list[pos] = resolver;
        } else {
            list.push(resolver);
        }
    }

    pub fn add_blocklist_domain(&self, domain: &str, category: u8) {
        self.blocklist.write().insert(domain, category);
    }

    pub fn metrics_snapshot(&self) -> EngineMetricsSnapshot {
        let (hits, misses, entries) = self.cache.stats();
        let ewma_map = self.ewma.read();
        let resolvers = self
            .resolvers
            .read()
            .iter()
            .map(|r| {
                let st = ewma_map.get(&r.id);
                ResolverMetricRow {
                    id: r.id.clone(),
                    name: r.name.clone(),
                    enabled: r.enabled,
                    ewma_ms: st.map(|s| s.ewma_ms).unwrap_or(0.0),
                    min_ms: st.map(|s| s.min_ms).unwrap_or(0.0),
                    timeouts: st.map(|s| s.timeouts).unwrap_or(0),
                }
            })
            .collect();

        EngineMetricsSnapshot {
            mode: *self.mode.read(),
            cache_hits: hits,
            cache_misses: misses,
            cache_entries: entries,
            blocklist_size: self.blocklist.read().len(),
            resolvers,
        }
    }

    pub async fn resolve_wire(&self, qname: &str, query_wire: &[u8]) -> Result<ResolveOutcome, String> {
        if query_wire.len() < 12 {
            return Err("Malformed DNS query (<12 bytes)".into());
        }
        let tx_id = [query_wire[0], query_wire[1]];

        // 1. O(L) Fast-path Blocklist Trie check
        if let Some(cat) = self.blocklist.read().match_domain(qname) {
            let blocked_wire = synthesize_nxdomain(query_wire);
            return Ok(ResolveOutcome {
                wire_response: blocked_wire,
                resolver_id: "dnsguard_ai_block".into(),
                latency_ms: 0.4,
                cache_hit: false,
                blocked_category: Some(cat),
                consensus_agreed: true,
            });
        }

        // 2. LRU/TTL Cache Lookup
        let cache_key = qname.to_ascii_lowercase();
        if let Some((cached, rid)) = self.cache.get(&cache_key, tx_id) {
            return Ok(ResolveOutcome {
                wire_response: cached,
                resolver_id: rid,
                latency_ms: 0.2,
                cache_hit: true,
                blocked_category: None,
                consensus_agreed: true,
            });
        }

        let active: Vec<ResolverEndpoint> = self
            .resolvers
            .read()
            .iter()
            .filter(|r| r.enabled)
            .cloned()
            .collect();

        if active.is_empty() {
            return Err("No enabled DNS resolvers in pool".into());
        }

        let mode = *self.mode.read();
        let outcome = match mode {
            RoutingMode::ParallelRace => self.resolve_parallel_race(&active, query_wire).await?,
            RoutingMode::AiSplitConsensus => self.resolve_consensus(&active, query_wire).await?,
            RoutingMode::FailoverChain => self.resolve_failover_chain(&active, query_wire).await?,
        };

        self.cache.put(
            cache_key,
            outcome.wire_response.clone(),
            outcome.resolver_id.clone(),
            120,
        );
        Ok(outcome)
    }

    async fn resolve_parallel_race(
        &self,
        active: &[ResolverEndpoint],
        query_wire: &[u8],
    ) -> Result<ResolveOutcome, String> {
        let (tx, mut rx) = tokio::sync::mpsc::channel::<Result<(String, Vec<u8>, f64), String>>(active.len());

        for resolver in active.iter().cloned() {
            let client = self.http_client.clone();
            let q = query_wire.to_vec();
            let timeout_ms = self.timeout_ms;
            let tx_clone = tx.clone();

            tokio::spawn(async move {
                let start = Instant::now();
                let res = send_single_query(&client, &resolver, &q, timeout_ms).await;
                let elapsed = start.elapsed().as_secs_f64() * 1000.0;
                let _ = match res {
                    Ok(wire) => tx_clone.send(Ok((resolver.id, wire, elapsed))).await,
                    Err(e) => tx_clone.send(Err(format!("{}: {}", resolver.id, e))).await,
                };
            });
        }
        drop(tx);

        let mut last_err = "All parallel resolvers timed out".to_string();
        while let Some(msg) = rx.recv().await {
            match msg {
                Ok((rid, wire, elapsed)) => {
                    if let Some(tr) = self.ewma.write().get_mut(&rid) {
                        tr.record_latency(elapsed);
                    }
                    return Ok(ResolveOutcome {
                        wire_response: wire,
                        resolver_id: rid,
                        latency_ms: elapsed,
                        cache_hit: false,
                        blocked_category: None,
                        consensus_agreed: true,
                    });
                }
                Err(e) => {
                    last_err = e;
                }
            }
        }
        Err(last_err)
    }

    async fn resolve_consensus(
        &self,
        active: &[ResolverEndpoint],
        query_wire: &[u8],
    ) -> Result<ResolveOutcome, String> {
        let quorum = active.iter().take(3).cloned().collect::<Vec<_>>();
        let mut handles = Vec::new();
        for resolver in quorum {
            let client = self.http_client.clone();
            let q = query_wire.to_vec();
            let timeout_ms = self.timeout_ms;
            handles.push(tokio::spawn(async move {
                let start = Instant::now();
                let res = send_single_query(&client, &resolver, &q, timeout_ms).await;
                let elapsed = start.elapsed().as_secs_f64() * 1000.0;
                (resolver.id, res, elapsed)
            }));
        }

        let mut responses: Vec<(String, Vec<u8>, f64)> = Vec::new();
        for h in handles {
            if let Ok((rid, Ok(wire), elapsed)) = h.await {
                if let Some(tr) = self.ewma.write().get_mut(&rid) {
                    tr.record_latency(elapsed);
                }
                responses.push((rid, wire, elapsed));
            }
        }

        if responses.is_empty() {
            return Err("AI Split Consensus failed: 0 quorum responses".into());
        }

        // Check RCODE agreement across quorum (low 4 bits of header byte 3)
        let first_rcode = responses[0].1.get(3).map(|b| b & 0x0F).unwrap_or(0);
        let agreed = responses
            .iter()
            .all(|(_, w, _)| w.get(3).map(|b| b & 0x0F).unwrap_or(0) == first_rcode);

        responses.sort_by(|a, b| a.2.partial_cmp(&b.2).unwrap_or(std::cmp::Ordering::Equal));
        let (rid, wire, elapsed) = responses.remove(0);

        Ok(ResolveOutcome {
            wire_response: wire,
            resolver_id: rid,
            latency_ms: elapsed,
            cache_hit: false,
            blocked_category: None,
            consensus_agreed: agreed,
        })
    }

    async fn resolve_failover_chain(
        &self,
        active: &[ResolverEndpoint],
        query_wire: &[u8],
    ) -> Result<ResolveOutcome, String> {
        let mut ordered = active.to_vec();
        {
            let ewma_map = self.ewma.read();
            ordered.sort_by(|a, b| {
                let sa = ewma_map.get(&a.id).map(|e| e.rank_score()).unwrap_or(100.0);
                let sb = ewma_map.get(&b.id).map(|e| e.rank_score()).unwrap_or(100.0);
                a.priority
                    .cmp(&b.priority)
                    .then_with(|| sa.partial_cmp(&sb).unwrap_or(std::cmp::Ordering::Equal))
            });
        }

        let mut last_err = "Failover chain exhausted".to_string();
        for resolver in ordered {
            let start = Instant::now();
            match send_single_query(&self.http_client, &resolver, query_wire, self.timeout_ms).await {
                Ok(wire) => {
                    let elapsed = start.elapsed().as_secs_f64() * 1000.0;
                    if let Some(tr) = self.ewma.write().get_mut(&resolver.id) {
                        tr.record_latency(elapsed);
                    }
                    return Ok(ResolveOutcome {
                        wire_response: wire,
                        resolver_id: resolver.id,
                        latency_ms: elapsed,
                        cache_hit: false,
                        blocked_category: None,
                        consensus_agreed: true,
                    });
                }
                Err(e) => {
                    if let Some(tr) = self.ewma.write().get_mut(&resolver.id) {
                        tr.record_timeout(self.timeout_ms as f64);
                    }
                    last_err = e;
                }
            }
        }
        Err(last_err)
    }
}

async fn send_single_query(
    http_client: &reqwest::Client,
    resolver: &ResolverEndpoint,
    query_wire: &[u8],
    timeout_ms: u64,
) -> Result<Vec<u8>, String> {
    let dur = Duration::from_millis(timeout_ms);
    match resolver.protocol {
        DnsProtocol::DoH => {
            let fut = async {
                let resp = http_client
                    .post(&resolver.endpoint)
                    .header("content-type", "application/dns-message")
                    .header("accept", "application/dns-message")
                    .body(query_wire.to_vec())
                    .send()
                    .await
                    .map_err(|e| e.to_string())?;
                if !resp.status().is_success() {
                    return Err(format!("DoH HTTP {}", resp.status()));
                }
                resp.bytes().await.map(|b| b.to_vec()).map_err(|e| e.to_string())
            };
            timeout(dur, fut).await.map_err(|_| "DoH timeout".to_string())?
        }
        DnsProtocol::DoT | DnsProtocol::DoQ => {
            // DoT (RFC 7858 TLS over TCP 853); DoQ falls back to DoT transport when QUIC endpoint is unavailable
            let fut = send_dot_query(&resolver.endpoint, &resolver.hostname, query_wire);
            timeout(dur, fut).await.map_err(|_| "DoT timeout".to_string())?
        }
        DnsProtocol::Udp => {
            let fut = async {
                let sock = UdpSocket::bind("0.0.0.0:0").await.map_err(|e| e.to_string())?;
                sock.send_to(query_wire, &resolver.endpoint)
                    .await
                    .map_err(|e| e.to_string())?;
                let mut buf = vec![0u8; 4096];
                let (n, _) = sock.recv_from(&mut buf).await.map_err(|e| e.to_string())?;
                buf.truncate(n);
                Ok(buf)
            };
            timeout(dur, fut).await.map_err(|_| "UDP timeout".to_string())?
        }
    }
}

async fn send_dot_query(endpoint: &str, sni_host: &str, query_wire: &[u8]) -> Result<Vec<u8>, String> {
    let mut root_store = rustls::RootCertStore::empty();
    root_store.extend(webpki_roots::TLS_SERVER_ROOTS.iter().cloned());

    let tls_config = rustls::ClientConfig::builder_with_provider(Arc::new(
        rustls::crypto::ring::default_provider(),
    ))
    .with_safe_default_protocol_versions()
    .map_err(|e| e.to_string())?
    .with_root_certificates(root_store)
    .with_no_client_auth();
    let connector = TlsConnector::from(Arc::new(tls_config));

    let tcp = TcpStream::connect(endpoint).await.map_err(|e| e.to_string())?;
    let server_name = rustls::pki_types::ServerName::try_from(sni_host.to_string())
        .map_err(|_| "Invalid SNI hostname".to_string())?;
    let mut tls = connector.connect(server_name, tcp).await.map_err(|e| e.to_string())?;

    let len_prefix = (query_wire.len() as u16).to_be_bytes();
    tls.write_all(&len_prefix).await.map_err(|e| e.to_string())?;
    tls.write_all(query_wire).await.map_err(|e| e.to_string())?;
    tls.flush().await.map_err(|e| e.to_string())?;

    let mut resp_len_buf = [0u8; 2];
    tls.read_exact(&mut resp_len_buf).await.map_err(|e| e.to_string())?;
    let resp_len = u16::from_be_bytes(resp_len_buf) as usize;
    let mut resp = vec![0u8; resp_len];
    tls.read_exact(&mut resp).await.map_err(|e| e.to_string())?;
    Ok(resp)
}

/// Builds an RFC 1035 NXDOMAIN response preserving transaction ID and question section.
pub fn synthesize_nxdomain(query_wire: &[u8]) -> Vec<u8> {
    let mut resp = query_wire.to_vec();
    if resp.len() >= 12 {
        resp[2] = 0x81; // QR=1, RD=1
        resp[3] = 0x83; // RA=1, RCODE=3 (NXDOMAIN)
        resp[6] = 0;
        resp[7] = 0; // ANCOUNT=0
        resp[8] = 0;
        resp[9] = 0; // NSCOUNT=0
        resp[10] = 0;
        resp[11] = 0; // ARCOUNT=0
    }
    resp
}
