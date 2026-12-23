use crate::multiplexer::{DnsProtocol, MultiDnsEngine, ResolverEndpoint, RoutingMode};
use once_cell::sync::Lazy;
use std::ffi::{CStr, CString};
use std::os::raw::{c_char, c_int, c_uchar};
use std::slice;
use tokio::runtime::Runtime;

static RUNTIME: Lazy<Runtime> = Lazy::new(|| {
    tokio::runtime::Builder::new_multi_thread()
        .worker_threads(2)
        .enable_all()
        .build()
        .expect("DnsGuard tokio runtime")
});

#[repr(C)]
pub struct DnsGuardHandle {
    engine: MultiDnsEngine,
}

#[no_mangle]
pub extern "C" fn dnsguard_engine_init() -> *mut DnsGuardHandle {
    let handle = Box::new(DnsGuardHandle {
        engine: MultiDnsEngine::new(),
    });
    Box::into_raw(handle)
}

#[no_mangle]
pub unsafe extern "C" fn dnsguard_engine_free(handle: *mut DnsGuardHandle) {
    if !handle.is_null() {
        drop(Box::from_raw(handle));
    }
}

#[no_mangle]
pub unsafe extern "C" fn dnsguard_set_mode(handle: *mut DnsGuardHandle, mode: c_int) -> c_int {
    if handle.is_null() {
        return -1;
    }
    let parsed = match mode {
        0 => RoutingMode::ParallelRace,
        1 => RoutingMode::AiSplitConsensus,
        2 => RoutingMode::FailoverChain,
        _ => return -2,
    };
    (*handle).engine.set_mode(parsed);
    0
}

#[no_mangle]
pub unsafe extern "C" fn dnsguard_add_resolver(
    handle: *mut DnsGuardHandle,
    id: *const c_char,
    name: *const c_char,
    endpoint: *const c_char,
    hostname: *const c_char,
    protocol: c_int,
    ai_role: *const c_char,
    priority: c_uchar,
) -> c_int {
    if handle.is_null() || id.is_null() || name.is_null() || endpoint.is_null() {
        return -1;
    }
    let to_str = |ptr: *const c_char| -> String {
        if ptr.is_null() {
            String::new()
        } else {
            CStr::from_ptr(ptr).to_string_lossy().into_owned()
        }
    };
    let proto = match protocol {
        0 => DnsProtocol::Udp,
        1 => DnsProtocol::DoT,
        2 => DnsProtocol::DoH,
        3 => DnsProtocol::DoQ,
        _ => DnsProtocol::DoH,
    };
    (*handle).engine.add_resolver(ResolverEndpoint {
        id: to_str(id),
        name: to_str(name),
        endpoint: to_str(endpoint),
        hostname: to_str(hostname),
        protocol: proto,
        ai_role: to_str(ai_role),
        enabled: true,
        priority,
    });
    0
}

#[no_mangle]
pub unsafe extern "C" fn dnsguard_add_blocklist_domain(
    handle: *mut DnsGuardHandle,
    domain: *const c_char,
    category: c_uchar,
) -> c_int {
    if handle.is_null() || domain.is_null() {
        return -1;
    }
    let d = CStr::from_ptr(domain).to_string_lossy();
    (*handle).engine.add_blocklist_domain(&d, category);
    0
}

/// Resolves a raw DNS wire query synchronously on the Tokio runtime and writes the wire response
/// into `out_buf`. Returns response byte length on success, or negative error code.
#[no_mangle]
pub unsafe extern "C" fn dnsguard_resolve_wire(
    handle: *mut DnsGuardHandle,
    qname: *const c_char,
    query_ptr: *const c_uchar,
    query_len: usize,
    out_buf: *mut c_uchar,
    out_capacity: usize,
) -> c_int {
    if handle.is_null() || qname.is_null() || query_ptr.is_null() || out_buf.is_null() {
        return -1;
    }
    let domain = CStr::from_ptr(qname).to_string_lossy().into_owned();
    let query = slice::from_raw_parts(query_ptr, query_len);

    let res = RUNTIME.block_on((*handle).engine.resolve_wire(&domain, query));
    match res {
        Ok(outcome) => {
            if outcome.wire_response.len() > out_capacity {
                return -3;
            }
            let out_slice = slice::from_raw_parts_mut(out_buf, outcome.wire_response.len());
            out_slice.copy_from_slice(&outcome.wire_response);
            outcome.wire_response.len() as c_int
        }
        Err(_) => -4,
    }
}

#[no_mangle]
pub unsafe extern "C" fn dnsguard_get_metrics_json(handle: *mut DnsGuardHandle) -> *mut c_char {
    if handle.is_null() {
        return std::ptr::null_mut();
    }
    let snap = (*handle).engine.metrics_snapshot();
    let json = serde_json::to_string(&snap).unwrap_or_else(|_| "{}".to_string());
    CString::new(json)
        .map(CString::into_raw)
        .unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub unsafe extern "C" fn dnsguard_free_string(ptr: *mut c_char) {
    if !ptr.is_null() {
        drop(CString::from_raw(ptr));
    }
}
