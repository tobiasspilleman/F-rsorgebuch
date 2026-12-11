package de.fuersorgebuch.audit;

/** Ergebnis einer Kettenprüfung. {@code firstBrokenSeq} ist {@code null}, wenn die Kette intakt ist. */
public record ChainCheck(boolean valid, long checked, Long firstBrokenSeq) {
}
