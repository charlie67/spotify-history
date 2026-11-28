@ManagedPlaylists
Feature: Playlists managed by the service can be created and have songs added to them

  Background:
    Given the POST URL "/api/token" is set to return the JSON from file "spotify/token/token-response.json"
    When I send an HTTP GET request to "/get-user-code?code=test-user-code"
    Then "RESPONSE_STATUS" should be "200"
    Given the URL "/v1/me" is set to return the JSON from file "spotify/me.json"
    And the POST URL "/v1/users/user-one/playlists" is set to return the JSON from file "spotify/playlists/created-playlist.json"
    And the POST URL "/v1/playlists/playlist-one/tracks?uris=spotify%3Atrack%3Atrackone" is set to return the JSON from file "spotify/playlists/snapshot.json"

  Scenario: A playlist is created with the given name and recorded as managed
    When I send an HTTP POST request to "/playlists" with the body from file: "managed-playlists/create-request.json"
    Then "RESPONSE_STATUS" should be "201"
    And the response body should match the file: "managed-playlists/created-response.json"
    And the POST URL "/v1/users/user-one/playlists" should have been called with the JSON from file "spotify/playlists/create-road-trip-request.json"
    And the managed playlist table should contain the following playlists:
      | id           | name      |
      | playlist-one | Road Trip |

  Scenario: Created playlists are listed
    When I send an HTTP POST request to "/playlists" with the body from file: "managed-playlists/create-request.json"
    And I send an HTTP GET request to "/playlists"
    Then "RESPONSE_STATUS" should be "200"
    And the response body should contain the following fields:
      | $[0].id   | playlist-one |
      | $[0].name | Road Trip    |

  Scenario: A playlist without a name is rejected and never reaches Spotify
    When I send an HTTP POST request to "/playlists" with the body from file: "managed-playlists/create-blank-name-request.json"
    Then "RESPONSE_STATUS" should be "400"
    And the POST URL "/v1/users/user-one/playlists" should have been called 0 times
    And the managed_playlist table should be empty

  Scenario: A song is added to a playlist created by the service
    When I send an HTTP POST request to "/playlists" with the body from file: "managed-playlists/create-request.json"
    And I send an HTTP POST request to "/playlists/playlist-one/tracks" with the body from file: "managed-playlists/add-track-request.json"
    Then "RESPONSE_STATUS" should be "200"
    And the response body should contain the following fields:
      | $.playlistId | playlist-one |
      | $.trackId    | trackone     |
      | $.snapshotId | snapshot-one |
    And the POST URL "/v1/playlists/playlist-one/tracks?uris=spotify%3Atrack%3Atrackone" should have been called 1 times

  Scenario: A song is added to a playlist the service already manages
    Given the following managed playlists exist:
      | id           | name      |
      | playlist-one | Road Trip |
    When I send an HTTP POST request to "/playlists/playlist-one/tracks" with the body from file: "managed-playlists/add-track-request.json"
    Then "RESPONSE_STATUS" should be "200"
    And the response body should contain the following fields:
      | $.playlistId | playlist-one |
      | $.trackId    | trackone     |
      | $.snapshotId | snapshot-one |
    And the POST URL "/v1/playlists/playlist-one/tracks?uris=spotify%3Atrack%3Atrackone" should have been called 1 times

  Scenario: A song cannot be added to a playlist the service does not manage
    # playlist-one exists in Spotify, and the signed in user could edit it, but this service did not
    # create it.
    When I send an HTTP POST request to "/playlists/playlist-one/tracks" with the body from file: "managed-playlists/add-track-request.json"
    Then "RESPONSE_STATUS" should be "404"
    And the POST URL "/v1/playlists/playlist-one/tracks?uris=spotify%3Atrack%3Atrackone" should have been called 0 times

  Scenario: Something that is not a track id is rejected
    Given the following managed playlists exist:
      | id           | name      |
      | playlist-one | Road Trip |
    When I send an HTTP POST request to "/playlists/playlist-one/tracks" with the body from file: "managed-playlists/add-invalid-track-request.json"
    Then "RESPONSE_STATUS" should be "400"

  Scenario: Spotify refusing a song is reported as a gateway error
    Given the following managed playlists exist:
      | id           | name      |
      | playlist-one | Road Trip |
    And the POST URL "/v1/playlists/playlist-one/tracks?uris=spotify%3Atrack%3Atrackone" is set to return status 400
    When I send an HTTP POST request to "/playlists/playlist-one/tracks" with the body from file: "managed-playlists/add-track-request.json"
    Then "RESPONSE_STATUS" should be "502"
