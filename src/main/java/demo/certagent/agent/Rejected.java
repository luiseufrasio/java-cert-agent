package demo.certagent.agent;

/** Left by a {@code @Decision} that stopped the workflow, so the REST resource can say why. */
public record Rejected(String reason) {
}
