package demo.certagent.agent;

import java.util.List;

/**
 * The reviewer agent's answer, shown in the editor before the question is saved.
 *
 * @param correct         true when the option the author marked is the right one
 * @param checkedBy       "run" when the code was compiled and run and an option states the result,
 *                        "model" when the verdict is only the LLM's opinion
 * @param realResult      what the code really did, empty when it was not run
 * @param suggestedAnswer the option that is right according to the review, -1 if unknown
 * @param feedback        a few sentences for the author
 * @param explanations    one explanation per option, for the author to edit
 */
public record Review(boolean correct, String checkedBy, String realResult, int suggestedAnswer,
                     String feedback, List<String> explanations) {
}
