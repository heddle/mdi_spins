# MDI Spins

Simulated Stern-Gerlach experiments with spin-1/2 and spin-1 atoms, to be built
on [MDI](https://github.com/heddle/mdi).

**Status:** only the physics engine exists so far. There is no application to
run yet.

## Build and test

You need Java 17 or later and Maven.

```bash
mvn verify
```

## The physics

`edu.cnu.mdi.spins.model` has no Swing. An `Experiment` is a set of devices and
the connections between them, and `Engine.solve` works out exactly where the
atoms go.

- **Directions** are polar angles in radians. Spin-1 states are listed in the
  order +1, 0, -1.
- **A magnet** turns the spin by its angle about its direction, the same angle
  for spin 1/2 and spin 1. In the original SPINS one step of the magnet setting
  is 10 degrees for spin 1/2 and 5 degrees for spin 1.
- **Unwatched beams** joined at the input of a device interfere. A **watched**
  analyzer records which way each atom went, so its beams do not.
- **Joining beams** at an analyzer or magnet is allowed only if their spin
  states are orthogonal whatever the initial state. No lossless device can merge
  them otherwise, and the engine reports an error. The outputs of one analyzer
  qualify, also with magnets along the analyzer's own axis in the arms.
  A counter accepts any beams.
- **Outputs that are not connected** are reported as exits, so the
  probabilities always add up to 1.

## Credits and license

Based on SPINS, copyright 2002 David H. McIntyre, Oregon State University,
written by Lichun Jia and David H. McIntyre after the original Macintosh program
by Daniel V. Schroeder (*Am. J. Phys.* **61**, 798 (1993)).

Copyright 2026 David Heddle. MDI Spins is free software under the GNU General
Public License, version 3 or (at your option) any later version. See
[LICENSE](LICENSE).
