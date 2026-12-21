package com.nevin.twizkit.feature;

/** Rough timings of the map's work, for the audit's before/after numbers. Costs two clock reads per call. */
public final class MapPerf {
	public static long minimapFrames;
	public static long minimapFrameNanos;
	public static long minimapRebuilds;
	public static long tickCount;
	public static long tickNanos;
	public static long worstTickNanos;
	public static long regionUploads;

	private MapPerf() {
	}

	public static void reset() {
		minimapFrames = minimapFrameNanos = minimapRebuilds = tickCount = tickNanos = worstTickNanos = regionUploads = 0;
	}

	public static String summary() {
		return String.format(java.util.Locale.ROOT, "minimap %.3f ms/frame (%d of %d frames redrawn), mapping %.3f ms/tick avg, %.2f ms worst, %d region uploads",
				minimapFrames == 0 ? 0 : minimapFrameNanos / 1e6 / minimapFrames, minimapRebuilds, minimapFrames,
				tickCount == 0 ? 0 : tickNanos / 1e6 / tickCount, worstTickNanos / 1e6, regionUploads);
	}
}
