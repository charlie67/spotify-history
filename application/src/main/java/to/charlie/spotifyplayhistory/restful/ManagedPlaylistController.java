package to.charlie.spotifyplayhistory.restful;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import org.apache.hc.core5.http.ParseException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import se.michaelthelin.spotify.exceptions.SpotifyWebApiException;
import to.charlie.spotifyplayhistory.domain.entity.ManagedPlaylistEntity;
import to.charlie.spotifyplayhistory.domain.service.ManagedPlaylistService;
import to.charlie.spotifyplayhistory.domain.service.ManagedPlaylistService.NotSignedInException;
import to.charlie.spotifyplayhistory.domain.service.ManagedPlaylistService.PlaylistNotManagedException;


/**
 * Playlists owned by this service. A playlist is created through {@code POST /playlists}, and
 * songs can then be added to it through {@code POST /playlists/{id}/tracks}. Songs cannot be added
 * to any playlist that was not created here.
 */
@RestController
@RequiredArgsConstructor
@Slf4j
@RequestMapping(path = "/playlists", produces = "application/json")
public class ManagedPlaylistController
{
  /** Spotify ids are base 62. Anything else is refused rather than passed on inside a URI. */
  private static final Pattern SPOTIFY_ID = Pattern.compile("[A-Za-z0-9]{1,64}");

  private static final int MAX_NAME_LENGTH = 255;

  private final ManagedPlaylistService managedPlaylistService;

  public record CreatePlaylistRequest(String name) {}

  public record AddTrackRequest(String trackId) {}

  public record AddTrackResponse(String playlistId, String trackId, String snapshotId) {}

  public record PlaylistResponse(String id, String name, Instant createdAt)
  {
    static PlaylistResponse from(ManagedPlaylistEntity entity)
    {
      return new PlaylistResponse(entity.getId(), entity.getName(), entity.getCreatedAt());
    }
  }

  @PostMapping
  public ResponseEntity<?> createPlaylist(@RequestBody CreatePlaylistRequest request)
      throws IOException, ParseException, SpotifyWebApiException
  {
    if (request == null || !StringUtils.hasText(request.name()))
    {
      return error(HttpStatus.BAD_REQUEST, "A playlist name is required");
    }

    String name = request.name().strip();
    if (name.length() > MAX_NAME_LENGTH)
    {
      return error(HttpStatus.BAD_REQUEST, "The playlist name must be at most " + MAX_NAME_LENGTH + " characters");
    }

    ManagedPlaylistEntity playlist = managedPlaylistService.createPlaylist(name);

    return ResponseEntity.status(HttpStatus.CREATED).body(PlaylistResponse.from(playlist));
  }

  @GetMapping
  public List<PlaylistResponse> listPlaylists()
  {
    return managedPlaylistService.listPlaylists().stream().map(PlaylistResponse::from).toList();
  }

  @GetMapping("/{playlistId}")
  public ResponseEntity<?> getPlaylist(@PathVariable String playlistId)
  {
    return managedPlaylistService.findPlaylist(playlistId)
        .<ResponseEntity<?>>map(playlist -> ResponseEntity.ok(PlaylistResponse.from(playlist)))
        .orElseGet(() -> notManaged(playlistId));
  }

  @PostMapping("/{playlistId}/tracks")
  public ResponseEntity<?> addTrack(@PathVariable String playlistId, @RequestBody AddTrackRequest request)
      throws IOException, ParseException, SpotifyWebApiException
  {
    if (request == null || request.trackId() == null || !SPOTIFY_ID.matcher(request.trackId()).matches())
    {
      return error(HttpStatus.BAD_REQUEST, "A valid Spotify track id is required");
    }

    String snapshotId = managedPlaylistService.addTrack(playlistId, request.trackId());

    return ResponseEntity.ok(new AddTrackResponse(playlistId, request.trackId(), snapshotId));
  }

  @ExceptionHandler(PlaylistNotManagedException.class)
  public ResponseEntity<?> onPlaylistNotManaged(PlaylistNotManagedException e)
  {
    return error(HttpStatus.NOT_FOUND, e.getMessage());
  }

  @ExceptionHandler(NotSignedInException.class)
  public ResponseEntity<?> onNotSignedIn(NotSignedInException e)
  {
    return error(HttpStatus.SERVICE_UNAVAILABLE, e.getMessage());
  }

  @ExceptionHandler({IOException.class, ParseException.class, SpotifyWebApiException.class})
  public ResponseEntity<?> onSpotifyError(Exception e)
  {
    log.error("Spotify request failed", e);

    return error(HttpStatus.BAD_GATEWAY, "Spotify request failed: " + e.getMessage());
  }

  private static ResponseEntity<?> notManaged(String playlistId)
  {
    return error(HttpStatus.NOT_FOUND, new PlaylistNotManagedException(playlistId).getMessage());
  }

  private static ResponseEntity<Map<String, String>> error(HttpStatus status, String message)
  {
    return ResponseEntity.status(status).body(Map.of("error", message));
  }
}
