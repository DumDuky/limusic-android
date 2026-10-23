//! Android PoToken stub.
//!
//! BotGuard's accepted tokens come from a minimal-DOM V8 runtime (`rustypipe-botguard`), and V8 has
//! no supported Android build for this dependency stack. The orchestrator already treats a missing
//! token as graceful degradation: it skips the web clients and resolves through `VISIONOS`, whose
//! URLs need no attestation. The stored session token and its DB key are left alone.
use std::sync::Arc;
use std::time::Duration;

use crate::db::Db;

pub struct PoTokenGenerator {
    _db: Arc<Db>,
}

impl PoTokenGenerator {
    pub fn new(db: Arc<Db>) -> Self {
        Self { _db: db }
    }

    pub async fn invalidate_session_token(&self) {}

    pub async fn get_session_po_token(&self, _visitor_data: &str) -> Option<String> {
        None
    }

    pub async fn get_streaming_po_token(
        &self,
        _video_id: &str,
        _visitor_data: &str,
    ) -> Option<String> {
        None
    }

    pub async fn prewarm(&self, _visitor_data: &str) {}

    pub async fn teardown_if_idle(&self, _idle: Duration) {}
}
