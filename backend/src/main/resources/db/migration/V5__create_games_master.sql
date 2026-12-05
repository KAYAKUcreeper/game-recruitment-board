CREATE TABLE games (
 code varchar(20) PRIMARY KEY CHECK (code ~ '^[A-Z][A-Z0-9_]{0,19}$'),
 display_name varchar(100) NOT NULL CHECK (char_length(display_name) > 0),
 sort_order smallint NOT NULL UNIQUE CHECK (sort_order > 0)
);

INSERT INTO games (code, display_name, sort_order) VALUES
 ('VALORANT', 'VALORANT', 1),
 ('APEX_LEGENDS', 'Apex Legends', 2),
 ('OVERWATCH', 'Overwatch', 3);

ALTER TABLE recruitments DROP CONSTRAINT recruitments_game_check;
ALTER TABLE recruitments ADD CONSTRAINT recruitments_game_fkey
 FOREIGN KEY (game) REFERENCES games(code) ON UPDATE RESTRICT ON DELETE RESTRICT;
