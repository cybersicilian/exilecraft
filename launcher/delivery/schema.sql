CREATE TABLE IF NOT EXISTS friends (
  kind TEXT NOT NULL CHECK(kind IN ('minecraft','microsoft')),
  subject TEXT NOT NULL,
  label TEXT NOT NULL,
  PRIMARY KEY(kind, subject)
);
CREATE TABLE IF NOT EXISTS sessions (
  digest TEXT PRIMARY KEY,
  kind TEXT NOT NULL,
  subject TEXT NOT NULL,
  expires INTEGER NOT NULL,
  FOREIGN KEY(kind,subject) REFERENCES friends(kind,subject) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS expiry ON sessions(expires);

CREATE TABLE IF NOT EXISTS trial_startup (
  session TEXT NOT NULL, seq INTEGER NOT NULL, received INTEGER NOT NULL, body TEXT NOT NULL,
  PRIMARY KEY(session, seq)
);
CREATE INDEX IF NOT EXISTS trial_time ON trial_startup(received);
