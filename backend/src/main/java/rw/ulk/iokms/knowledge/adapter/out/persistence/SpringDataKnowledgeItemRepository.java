package rw.ulk.iokms.knowledge.adapter.out.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface SpringDataKnowledgeItemRepository extends JpaRepository<KnowledgeItemEntity, UUID> {}
