package edu.cnu.mdi.spins.view;

import java.util.List;

import edu.cnu.mdi.spins.model.Complex;
import edu.cnu.mdi.spins.model.ComplexText;
import edu.cnu.mdi.spins.model.Direction;
import edu.cnu.mdi.spins.model.ExperimentException;
import edu.cnu.mdi.spins.model.InitialState;
import edu.cnu.mdi.spins.model.SpinSystem;

/**
 * A state vector as it was typed. It need not be normalized.
 *
 * @param basis      X, Y or Z: the spin states that the amplitudes belong to. SU(3)
 *                   has only one basis and ignores it.
 * @param amplitudes three, in the order of an analyzer's outputs from the top. Spin
 *                   1/2 uses the first two.
 */
record UserState(String basis, List<String> amplitudes) {

    static final UserState DEFAULT = new UserState("Z", List.of("1", "0", "0"));

    UserState {
        amplitudes = List.copyOf(amplitudes);
    }

    InitialState state(SpinSystem system) {
        Direction direction = Settings.DEFAULT.along(basis).direction();
        List<Complex> numbers = amplitudes.stream().limit(system.dimension()).map(ComplexText::parse).toList();
        try {
            return InitialState.superposition(system, direction, numbers);
        } catch (IllegalArgumentException e) {
            throw new ExperimentException(numbers.stream().allMatch(n -> n.normSquared() == 0)
                    ? "The gun's amplitudes are all zero" : "The gun's amplitudes cannot be normalized");
        }
    }
}
