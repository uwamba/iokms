package rw.ulk.iokms.assistant.application;

import java.util.List;

/** Receives an answer as it is made, in this order: sources, tokens, end (spec D6 §2). */
public interface AnswerListener {

  void sources(List<Source> sources);

  void token(String text);

  void end(AnswerEnd end);
}
