package com.nevin.twizkit.hooks;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.objectweb.asm.Handle;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.Mixins;
import org.spongepowered.asm.mixin.extensibility.IMixinConfig;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinErrorHandler;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * Keeps a new Minecraft version from crashing the game when one of TwizKit's hooks no longer fits.
 *
 * Mixin normally crashes when a hook can't find its place in the game's code. TwizKit turns that off
 * (defaultRequire 0, required false) and checks for itself: a whole hook class that fails is skipped,
 * and after each hook class is applied, every handler is checked to make sure the game's code really
 * calls it. Anything that didn't attach is recorded, so the matching feature can be reported as off.
 *
 * Loaded by Mixin before the game, so this must not touch any Minecraft classes.
 */
public final class HookGuard implements IMixinConfigPlugin, IMixinErrorHandler {
	private static final String CONFIG = "twizkit.mixins.json";
	private static final String PROPERTY = "twizkit.brokenHooks";
	private static final Set<String> INJECTORS = Set.of(
			"Lorg/spongepowered/asm/mixin/injection/Inject;",
			"Lorg/spongepowered/asm/mixin/injection/Redirect;",
			"Lorg/spongepowered/asm/mixin/injection/ModifyArg;",
			"Lorg/spongepowered/asm/mixin/injection/ModifyArgs;",
			"Lorg/spongepowered/asm/mixin/injection/ModifyVariable;",
			"Lorg/spongepowered/asm/mixin/injection/ModifyConstant;",
			"Lcom/llamalad7/mixinextras/injector/ModifyReturnValue;",
			"Lcom/llamalad7/mixinextras/injector/ModifyExpressionValue;",
			"Lcom/llamalad7/mixinextras/injector/ModifyReceiver;",
			"Lcom/llamalad7/mixinextras/injector/v2/WrapWithCondition;",
			"Lcom/llamalad7/mixinextras/injector/wrapoperation/WrapOperation;",
			"Lcom/llamalad7/mixinextras/injector/wrapmethod/WrapMethod;");

	/**
	 * Broken hooks: "Mixin" for a whole hook class, "Mixin.handler" for one handler, mapped to the reason.
	 * Kept in the system properties because Mixin may load this class with a different class loader
	 * from the rest of the mod.
	 */
	@SuppressWarnings("unchecked")
	/** Checks every changed class right away. Only for the test run, after all classes are loaded. */
	public static Map<String, String> brokenAfterFullLoad() {
		LateCheck.flush(0);
		return brokenMap();
	}

	public static Map<String, String> broken() {
		LateCheck.flush(2_000_000_000L);
		return brokenMap();
	}

	@SuppressWarnings("unchecked")
	private static Map<String, String> brokenMap() {
		synchronized (System.getProperties()) {
			Object map = System.getProperties().get(PROPERTY);
			if (!(map instanceof Map)) {
				map = new ConcurrentHashMap<String, String>();
				System.getProperties().put(PROPERTY, map);
			}
			return (Map<String, String>) map;
		}
	}

	private static final Set<String> TEST_ONLY = Set.of("ConnectScreenAccessor", "MouseHandlerAccessor", "JoinMultiplayerScreenAccessor");
	private static final Map<String, List<String[]>> PENDING = new ConcurrentHashMap<>();
	private static boolean lateCheck;

	private static String simpleName(String className) {
		return className.substring(className.lastIndexOf('.') + 1);
	}

	private static void record(String key, String reason) {
		if (brokenMap().putIfAbsent(key, reason) == null) {
			System.err.println("[TwizKit] Hook " + key + " did not attach, that feature is off: " + reason);
		}
	}

	// ---- config plugin ----

	@Override
	public void onLoad(String mixinPackage) {
		Mixins.registerErrorHandlerClass(HookGuard.class.getName());
		lateCheck = LateCheck.register();
	}

	@Override
	public String getRefMapperConfig() {
		return null;
	}

	@Override
	public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
		// hooks only the test and showcase runs use stay off in normal play: fewer things to break on a new version
		if (TEST_ONLY.contains(simpleName(mixinClassName))) {
			return System.getProperty("twizkit.audit") != null || System.getProperty("twizkit.showcase") != null;
		}
		return true;
	}

	@Override
	public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
	}

	@Override
	public List<String> getMixins() {
		return null;
	}

	@Override
	public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
	}

	@Override
	public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
		String mixin = simpleName(mixinClassName);
		for (MethodNode handler : mixinInfo.getClassNode(0).methods) {
			if (isInjector(handler)) {
				PENDING.computeIfAbsent(targetClass.name, k -> new java.util.ArrayList<>()).add(new String[] {mixin, handler.name});
			}
		}
		if (!lateCheck) {
			verify(targetClass);
		}
	}

	/**
	 * Checks every handler waiting on this class. Runs once the class is completely finished, because
	 * MixinExtras attaches some kinds of hooks after the normal Mixin pass.
	 */
	static void verify(ClassNode targetClass) {
		List<String[]> pending = PENDING.remove(targetClass.name);
		if (pending == null) {
			return;
		}
		String target = simpleName(targetClass.name.replace('/', '.'));
		for (String[] entry : pending) {
			String merged = findMerged(targetClass, entry[1]);
			if (merged == null) {
				record(entry[0] + "." + entry[1], "handler missing from " + target);
			} else if (!isCalled(targetClass, merged)) {
				record(entry[0] + "." + entry[1], "its place in " + target + " was not found");
			}
		}
	}

	private static boolean isInjector(MethodNode method) {
		for (List<AnnotationNode> list : java.util.Arrays.asList(method.visibleAnnotations, method.invisibleAnnotations)) {
			if (list != null) {
				for (AnnotationNode annotation : list) {
					if (INJECTORS.contains(annotation.desc)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	/** Mixin copies handlers into the game class, renamed like "handler$zza000$twizkit$name". */
	private static String findMerged(ClassNode target, String handler) {
		for (MethodNode method : target.methods) {
			if (method.name.equals(handler) || method.name.endsWith("$" + handler)) {
				return method.name;
			}
		}
		return null;
	}

	private static boolean isCalled(ClassNode target, String name) {
		for (MethodNode method : target.methods) {
			if (method.instructions == null) {
				continue;
			}
			for (AbstractInsnNode insn : method.instructions) {
				if (insn instanceof MethodInsnNode call && call.name.equals(name) && call.owner.equals(target.name)) {
					return true;
				}
				if (insn instanceof InvokeDynamicInsnNode indy) {
					for (Object arg : indy.bsmArgs) {
						if (arg instanceof Handle handle && handle.getName().equals(name)) {
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	// ---- error handler: a hook class that fails is skipped instead of crashing ----

	private static boolean ours(IMixinInfo mixin) {
		return mixin != null && mixin.getConfig() != null && CONFIG.equals(mixin.getConfig().getName());
	}

	@Override
	public ErrorAction onPrepareError(IMixinConfig config, Throwable th, IMixinInfo mixin, ErrorAction action) {
		if (ours(mixin) && System.getProperty("twizkit.strictHooks") == null) {
			record(simpleName(mixin.getClassName()), String.valueOf(th.getMessage()));
			return ErrorAction.WARN;
		}
		return action;
	}

	@Override
	public ErrorAction onApplyError(String targetClassName, Throwable th, IMixinInfo mixin, ErrorAction action) {
		if (ours(mixin) && System.getProperty("twizkit.strictHooks") == null) {
			record(simpleName(mixin.getClassName()), String.valueOf(th.getMessage()));
			return ErrorAction.WARN;
		}
		return action;
	}
}
