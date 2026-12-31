package rw.ulk.iokms.jobs.application;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import rw.ulk.iokms.jobs.domain.Job;

/** An in-memory {@link JobQueue} that behaves like the Redis one and can be told to fail. */
final class FakeQueue implements JobQueue {

  final Deque<Job> waiting = new ArrayDeque<>();
  final List<Job> running = new ArrayList<>();
  final Map<Job, String> dead = new LinkedHashMap<>();
  final Map<Job, Duration> delayed = new LinkedHashMap<>();
  boolean down;

  @Override
  public void push(Job job) {
    failIfDown();
    waiting.addLast(job);
  }

  @Override
  public Optional<Job> take(Duration wait) {
    failIfDown();
    Job job = waiting.pollFirst();
    if (job != null) {
      running.add(job);
    }
    return Optional.ofNullable(job);
  }

  @Override
  public void done(Job job) {
    running.remove(job);
  }

  @Override
  public void retryLater(Job taken, Job next, Duration delay) {
    delayed.put(next, delay);
    done(taken);
  }

  /** Lets every delayed retry's time pass: they join the queue. */
  void releaseDelayed() {
    waiting.addAll(delayed.keySet());
    delayed.clear();
  }

  @Override
  public void deadLetter(Job job, String reason) {
    dead.put(job, reason);
    done(job);
  }

  @Override
  public int recoverUnfinished() {
    int recovered = running.size();
    running.forEach(waiting::addFirst);
    running.clear();
    return recovered;
  }

  private void failIfDown() {
    if (down) {
      throw new IllegalStateException("queue is down");
    }
  }
}
