package rw.ulk.iokms.access.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import rw.ulk.iokms.IntegrationTest;
import rw.ulk.iokms.TestData;
import rw.ulk.iokms.access.application.UserDirectory;
import rw.ulk.iokms.access.application.UserProfile;
import rw.ulk.iokms.access.domain.Classification;
import rw.ulk.iokms.shared.domain.UserId;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;

@IntegrationTest
@Transactional
class JdbcUserDirectoryIT {

  @Autowired private UserDirectory directory;
  @Autowired private JdbcTemplate jdbc;
  @Autowired private PlatformTransactionManager transactions;

  private static UserId someone() {
    return new UserId("kc-" + UUID.randomUUID());
  }

  @Test
  void aFirstSignInRecordsTheUserAsANewcomer() {
    UserId id = someone();

    UserProfile profile = directory.profileOf(id, "Alice Uwase");

    assertThat(profile).isEqualTo(UserProfile.newcomer());
    assertThat(
            jdbc.queryForObject(
                "SELECT display_name FROM app_user WHERE id = ?", String.class, id.value()))
        .isEqualTo("Alice Uwase");
  }

  @Test
  @Transactional(propagation = Propagation.NOT_SUPPORTED)
  void aFirstRequestThatOnlyReadsStillRecordsTheUser() {
    UserId id = someone();
    TransactionTemplate readOnly = new TransactionTemplate(transactions);
    readOnly.setReadOnly(true);

    UserProfile profile = readOnly.execute(status -> directory.profileOf(id, "Eve"));

    assertThat(profile).isEqualTo(UserProfile.newcomer());
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM app_user WHERE id = ?", Integer.class, id.value()))
        .isOne();
  }

  @Test
  void aKnownUserGetsTheDepartmentAndClearanceAnAdministratorSet() {
    UUID department = TestData.department(jdbc);
    String id = TestData.user(jdbc, department);
    jdbc.update("UPDATE app_user SET clearance = 'RESTRICTED' WHERE id = ?", id);
    String name =
        jdbc.queryForObject("SELECT name FROM department WHERE id = ?", String.class, department);

    UserProfile profile = directory.profileOf(new UserId(id), "ignored");

    assertThat(profile)
        .isEqualTo(
            new UserProfile(
                Optional.of(new DepartmentId(department)), name, Classification.RESTRICTED));
  }

  @Test
  void signingInAgainKeepsOneRow() {
    UserId id = someone();

    directory.profileOf(id, "First");
    directory.profileOf(id, "Second");

    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM app_user WHERE id = ?", Integer.class, id.value()))
        .isEqualTo(1);
  }
}
