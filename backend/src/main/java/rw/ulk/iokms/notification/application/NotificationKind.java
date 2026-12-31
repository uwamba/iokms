package rw.ulk.iokms.notification.application;

/** What a notification is about, so the app can show it with the right link and icon. */
public enum NotificationKind {
  /** An item the user owns fell due for review: confirm it or retire it (spec D4 §4). */
  REVIEW_DUE
}
