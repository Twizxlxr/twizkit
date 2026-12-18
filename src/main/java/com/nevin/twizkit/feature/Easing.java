package com.nevin.twizkit.feature;

import com.nevin.twizkit.config.ModConfig.Transition;

/** Standard easing curves; all map 0..1 to 0..1. */
public final class Easing {
	private Easing() {
	}

	public static double apply(Transition transition, double t) {
		t = Math.clamp(t, 0.0, 1.0);
		return switch (transition) {
			case INSTANT -> t > 0 ? 1 : 0;
			case LINEAR -> t;
			case EASE_IN_SINE -> 1 - Math.cos(t * Math.PI / 2);
			case EASE_OUT_SINE -> Math.sin(t * Math.PI / 2);
			case EASE_IN_OUT_SINE -> -(Math.cos(Math.PI * t) - 1) / 2;
			case EASE_IN_QUAD -> t * t;
			case EASE_OUT_QUAD -> 1 - (1 - t) * (1 - t);
			case EASE_IN_OUT_QUAD -> t < 0.5 ? 2 * t * t : 1 - Math.pow(-2 * t + 2, 2) / 2;
			case EASE_IN_CUBIC -> t * t * t;
			case EASE_OUT_CUBIC -> 1 - Math.pow(1 - t, 3);
			case EASE_IN_OUT_CUBIC -> t < 0.5 ? 4 * t * t * t : 1 - Math.pow(-2 * t + 2, 3) / 2;
			case EASE_IN_EXP -> t == 0 ? 0 : Math.pow(2, 10 * t - 10);
			case EASE_OUT_EXP -> t == 1 ? 1 : 1 - Math.pow(2, -10 * t);
			case EASE_IN_OUT_EXP -> t == 0 ? 0 : t == 1 ? 1
					: t < 0.5 ? Math.pow(2, 20 * t - 10) / 2 : (2 - Math.pow(2, -20 * t + 10)) / 2;
		};
	}

	/**
	 * A value that animates between 0 and 1 with one curve going up and another going down,
	 * without jumping when the direction flips halfway.
	 */
	public static final class Animation {
		private double t;
		private double value;
		private boolean rising = true;

		public double value() {
			return value;
		}

		public double update(boolean up, double seconds, double upTime, double downTime, Transition upCurve, Transition downCurve) {
			if (up != rising) {
				rising = up;
				t = solve(up, upCurve, downCurve, value);
			}
			if (up) {
				t = upTime <= 0 ? 1 : Math.min(1, t + seconds / upTime);
			} else {
				t = downTime <= 0 ? 0 : Math.max(0, t - seconds / downTime);
			}
			value = curve(up, upCurve, downCurve, t);
			return value;
		}

		private static double curve(boolean up, Transition upCurve, Transition downCurve, double t) {
			return up ? apply(upCurve, t) : 1 - apply(downCurve, 1 - t);
		}

		/** Finds the t that gives the current value on the new curve (both curves only increase). */
		private static double solve(boolean up, Transition upCurve, Transition downCurve, double target) {
			double lo = 0;
			double hi = 1;
			for (int i = 0; i < 30; i++) {
				double mid = (lo + hi) / 2;
				if (curve(up, upCurve, downCurve, mid) < target) {
					lo = mid;
				} else {
					hi = mid;
				}
			}
			return (lo + hi) / 2;
		}
	}
}
