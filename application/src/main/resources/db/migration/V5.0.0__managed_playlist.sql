-- Playlists this service created through its own API. Only playlists recorded here can have songs
-- added to them through the service, so it cannot be used to edit any other playlist the signed in
-- user happens to be able to change. The id is the playlist's Spotify id.
CREATE TABLE managed_playlist
(
    id         VARCHAR(255)             NOT NULL,
    name       VARCHAR(255)             NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_managed_playlist PRIMARY KEY (id)
);
