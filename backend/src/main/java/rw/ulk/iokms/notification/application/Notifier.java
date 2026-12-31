package rw.ulk.iokms.notification.application;

/**
 * Sends a notification (spec D4 §4: "email or in-app"). Today it is stored for the app; an email
 * sender can be added as a second implementation without changing any caller.
 */
// A port that adapters implement, not a lambda target
@SuppressWarnings("PMD.ImplicitFunctionalInterface")
public interface Notifier {

  /**
   * Stores or sends it in the caller's transaction, so it is never sent for a rolled-back change.
   */
  void send(Notification notification);
}
