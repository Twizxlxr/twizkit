package com.nevin.twizkit.hooks;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.transformer.IMixinTransformer;
import org.spongepowered.asm.mixin.transformer.ext.Extensions;
import org.spongepowered.asm.mixin.transformer.ext.IExtension;
import org.spongepowered.asm.mixin.transformer.ext.ITargetClassContext;

/** A Mixin extension that runs after everything else (MixinExtras included) has changed a class. */
final class LateCheck implements IExtension {
	private record Ready(ClassNode node, long time) {
	}

	private static final List<Ready> READY = new ArrayList<>();

	private LateCheck() {
	}

	/** Checks finished classes that were changed at least this long ago. */
	static void flush(long minAgeNanos) {
		List<Ready> due = new ArrayList<>();
		synchronized (READY) {
			long now = System.nanoTime();
			READY.removeIf(ready -> {
				if (now - ready.time() >= minAgeNanos) {
					due.add(ready);
					return true;
				}
				return false;
			});
		}
		due.forEach(ready -> HookGuard.verify(ready.node()));
	}

	/** Adds the check to the end of Mixin's extension list. False if that isn't possible. */
	@SuppressWarnings("unchecked")
	static boolean register() {
		try {
			Object transformer = MixinEnvironment.getCurrentEnvironment().getActiveTransformer();
			if (!(transformer instanceof IMixinTransformer mixinTransformer) || !(mixinTransformer.getExtensions() instanceof Extensions extensions)) {
				return false;
			}
			LateCheck check = new LateCheck();
			extensions.add(check);
			// Extensions that are already switched on are kept in a separate list, so add it there too.
			Field field = Extensions.class.getDeclaredField("activeExtensions");
			field.setAccessible(true);
			List<IExtension> active = new ArrayList<>((List<IExtension>) field.get(extensions));
			if (!active.contains(check)) {
				active.add(check);
				field.set(extensions, Collections.unmodifiableList(active));
			}
			return true;
		} catch (ReflectiveOperationException | RuntimeException e) {
			System.err.println("[TwizKit] Hook checks will skip MixinExtras hooks: " + e);
			return false;
		}
	}

	@Override
	public boolean checkActive(MixinEnvironment environment) {
		return true;
	}

	@Override
	public void preApply(ITargetClassContext context) {
		// Mixin changes one class at a time, so the class before this one is now completely finished.
		flush(0);
	}

	@Override
	public void postApply(ITargetClassContext context) {
		// Other extensions (MixinExtras) may still change this class after this, so check it later.
		READY.add(new Ready(context.getClassNode(), System.nanoTime()));
	}

	@Override
	public void export(MixinEnvironment env, String name, boolean force, ClassNode classNode) {
	}
}
