package ir.msi.education.infrastructure;

import ir.msi.education.domain.CategoryGroup;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface CategoryGroupRepository extends JpaRepository<CategoryGroup, UUID> {

    List<CategoryGroup> findAllByOrderByPositionAscNameAsc();

    Optional<CategoryGroup> findByName(String name);

    @Query("select coalesce(max(g.position), -1) from CategoryGroup g")
    int lastPosition();
}
