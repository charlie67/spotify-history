package to.charlie.spotifyplayhistory.domain.service;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.apache.hc.core5.http.ParseException;
import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import se.michaelthelin.spotify.exceptions.SpotifyWebApiException;
import se.michaelthelin.spotify.model_objects.specification.Playlist;
import to.charlie.spotifyplayhistory.domain.entity.ManagedPlaylistEntity;
import to.charlie.spotifyplayhistory.domain.repository.ManagedPlaylistRepository;


/**
 * Creates playlists and adds songs to them, but only to playlists it created itself. Every playlist
 * made here is recorded in the database, and a request to add a song to a playlist that is not
 * recorded is refused before anything is sent to Spotify.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ManagedPlaylistService
{
  private final SpotifyApiService spotifyApiService;

  private final ManagedPlaylistRepository managedPlaylistRepository;

  public ManagedPlaylistEntity createPlaylist(String name) throws IOException, ParseException, SpotifyWebApiException
  {
    requireSignedIn();

    Playlist playlist = spotifyApiService.createPlaylist(name);
    log.info("Created managed playlist {} ({})", playlist.getId(), name);

    return managedPlaylistRepository.save(ManagedPlaylistEntity.builder()
        .id(playlist.getId())
        .name(name)
        .createdAt(Instant.now())
        .build());
  }

  public List<ManagedPlaylistEntity> listPlaylists()
  {
    return managedPlaylistRepository.findAllByOrderByCreatedAtAsc();
  }

  public Optional<ManagedPlaylistEntity> findPlaylist(String playlistId)
  {
    return managedPlaylistRepository.findById(playlistId);
  }

  /**
   * Adds a song to a playlist this service manages.
   *
   * @return the playlist's new Spotify snapshot id
   * @throws PlaylistNotManagedException when the playlist was not created by this service
   */
  public String addTrack(String playlistId, String trackId) throws IOException, ParseException, SpotifyWebApiException
  {
    if (!managedPlaylistRepository.existsById(playlistId))
    {
      throw new PlaylistNotManagedException(playlistId);
    }

    requireSignedIn();

    return spotifyApiService.addTracksToPlaylist(playlistId, List.of(trackId));
  }

  private void requireSignedIn()
  {
    if (!spotifyApiService.isLoggedIn())
    {
      throw new NotSignedInException();
    }
  }

  public static class PlaylistNotManagedException extends RuntimeException
  {
    public PlaylistNotManagedException(String playlistId)
    {
      super("Playlist " + playlistId + " is not managed by this service");
    }
  }

  public static class NotSignedInException extends RuntimeException
  {
    public NotSignedInException()
    {
      super("Not signed in to Spotify, sign in at /login first");
    }
  }
}
