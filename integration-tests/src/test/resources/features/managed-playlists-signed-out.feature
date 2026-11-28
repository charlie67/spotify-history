@ManagedPlaylists
Feature: Managed playlists need a Spotify sign in

  Scenario: Creating a playlist while signed out is refused
    When I send an HTTP POST request to "/playlists" with the body from file: "managed-playlists/create-request.json"
    Then "RESPONSE_STATUS" should be "503"
    And the managed_playlist table should be empty
