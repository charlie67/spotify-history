package to.charlie.spotifyplayhistory.domain.repository;

import java.util.List;

import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import to.charlie.spotifyplayhistory.domain.entity.ManagedPlaylistEntity;


@Repository
public interface ManagedPlaylistRepository extends CrudRepository<ManagedPlaylistEntity, String>
{
  List<ManagedPlaylistEntity> findAllByOrderByCreatedAtAsc();
}
