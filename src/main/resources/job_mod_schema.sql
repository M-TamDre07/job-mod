PRAGMA journal_mode = WAL;
PRAGMA synchronous = NORMAL;
PRAGMA foreign_keys = ON;

CREATE TABLE IF NOT EXISTS schema_migrations (
    version INTEGER PRIMARY KEY,
    applied_at_ms INTEGER NOT NULL
);

-- A. Episodic Memory
CREATE TABLE IF NOT EXISTS episodic_memory (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    character_id TEXT NOT NULL,
    event_type TEXT NOT NULL,
    summary TEXT NOT NULL,
    dimension TEXT NOT NULL,
    pos_x INTEGER, pos_y INTEGER, pos_z INTEGER,
    outcome_success INTEGER NOT NULL,
    efficiency_score REAL DEFAULT 0.0,
    recovery_action TEXT DEFAULT '',
    game_tick INTEGER NOT NULL,
    created_at_ms INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_episodic_char_tick ON episodic_memory(character_id, game_tick DESC);
CREATE INDEX IF NOT EXISTS idx_episodic_type ON episodic_memory(event_type, outcome_success);

-- B. Semantic Memory
CREATE TABLE IF NOT EXISTS semantic_memory (
    fact_key TEXT PRIMARY KEY,
    category TEXT NOT NULL,
    payload_json TEXT NOT NULL,
    source TEXT NOT NULL,
    validation_status TEXT NOT NULL,
    mc_version TEXT NOT NULL,
    retrieved_at_ms INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_semantic_category ON semantic_memory(category, validation_status);

-- C. Procedural Memory
CREATE TABLE IF NOT EXISTS procedural_memory (
    procedure_id TEXT PRIMARY KEY,
    skill_id TEXT NOT NULL,
    character_id TEXT NOT NULL,
    strategy_json TEXT NOT NULL,
    success_count INTEGER DEFAULT 0,
    failure_count INTEGER DEFAULT 0,
    avg_efficiency REAL DEFAULT 0.5,
    updated_at_ms INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_procedural_skill ON procedural_memory(skill_id, avg_efficiency DESC);

-- D. Social Memory
CREATE TABLE IF NOT EXISTS social_memory (
    player_uuid TEXT PRIMARY KEY,
    trust_score REAL NOT NULL,
    familiarity REAL NOT NULL,
    relation_state TEXT NOT NULL,
    warning_count INTEGER DEFAULT 0,
    stolen_item_count INTEGER DEFAULT 0,
    breach_count INTEGER DEFAULT 0,
    hostile INTEGER DEFAULT 0,
    preferences_json TEXT DEFAULT '{}',
    last_incident_summary TEXT DEFAULT '',
    updated_tick INTEGER NOT NULL
);

-- E. Skill & Behavioral Memory
CREATE TABLE IF NOT EXISTS skill_memory (
    character_id TEXT NOT NULL,
    skill_id TEXT NOT NULL,
    level INTEGER NOT NULL DEFAULT 1,
    xp INTEGER NOT NULL DEFAULT 0,
    success_total INTEGER NOT NULL DEFAULT 0,
    failure_total INTEGER NOT NULL DEFAULT 0,
    avg_efficiency REAL NOT NULL DEFAULT 0.5,
    updated_at_ms INTEGER NOT NULL,
    PRIMARY KEY (character_id, skill_id)
);

CREATE TABLE IF NOT EXISTS player_behavior_patterns (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    player_uuid TEXT NOT NULL,
    pattern_type TEXT NOT NULL,
    pattern_key TEXT NOT NULL,
    confidence REAL NOT NULL,
    sample_count INTEGER NOT NULL DEFAULT 1,
    last_observed_tick INTEGER NOT NULL,
    UNIQUE(player_uuid, pattern_type, pattern_key)
);

CREATE TABLE IF NOT EXISTS twin_alerts (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    sender_id TEXT NOT NULL,
    receiver_id TEXT NOT NULL,
    alert_type TEXT NOT NULL,
    player_uuid TEXT DEFAULT '',
    payload_json TEXT NOT NULL,
    acknowledged INTEGER NOT NULL DEFAULT 0,
    game_tick INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS notes (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    player_uuid TEXT NOT NULL,
    kind TEXT NOT NULL,
    text TEXT NOT NULL,
    dimension TEXT NOT NULL,
    pos_x INTEGER NOT NULL, pos_y INTEGER NOT NULL, pos_z INTEGER NOT NULL,
    updated_at_ms INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_notes_player ON notes(player_uuid, id DESC);

CREATE TABLE IF NOT EXISTS aliases (
    player_uuid TEXT NOT NULL,
    phrase TEXT NOT NULL,
    command TEXT NOT NULL,
    PRIMARY KEY (player_uuid, phrase)
);
