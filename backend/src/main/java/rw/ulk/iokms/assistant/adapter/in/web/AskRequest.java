package rw.ulk.iokms.assistant.adapter.in.web;

/** The body of {@code POST /api/ask}; the Assistant checks the question itself. */
record AskRequest(String question) {}
