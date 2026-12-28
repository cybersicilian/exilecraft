import malte0811.ferritecore.mixin.config.FerriteMixinConfig;

/** Use the pinned post-apply field rewrite without initializing a game config directory. */
public final class Wire extends FerriteMixinConfig {
    public Wire() { super(null); }
    @Override public boolean shouldApplyMixin(String name,String mixin) { return true; }
}
