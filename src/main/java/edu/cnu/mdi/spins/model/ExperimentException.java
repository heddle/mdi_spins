package edu.cnu.mdi.spins.model;

/** The experiment cannot be built or run as drawn. The message says why. */
public class ExperimentException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public ExperimentException(String message) {
        super(message);
    }
}
