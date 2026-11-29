package com.skypath.search;

import com.skypath.domain.Airport;
import java.time.Duration;

/** Time spent on the ground at {@code airport} between two consecutive segments. */
public record Layover(Airport airport, Duration duration, boolean international) {
}
