package onimaru.animation;

import java.util.List;

/** An animation file that can't be used, and every reason why, with line numbers. */
public final class AnimationMistakes extends IllegalArgumentException {
    private static final long serialVersionUID = 1;
    private final transient List<String> problems;

    AnimationMistakes(List<String> problems) { super(String.join("\n", problems)); this.problems = List.copyOf(problems); }

    public List<String> problems() { return problems; }
}
