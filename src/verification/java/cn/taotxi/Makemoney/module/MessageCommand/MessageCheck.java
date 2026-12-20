package cn.taotxi.Makemoney.module.MessageCommand;

public final class MessageCheck {
    public static void run() {
        var rule = MessageCommand.CompiledRule.compile("^(a)?(.+)$", "x${1:default}:${2}:${0}.${1}");
        var match = rule.pattern().matcher("$1\\x");
        assert match.find();
        assert rule.render(match).equals("xdefault:$1\\x:$1\\x.");

        MessageCommand.initialize();
        var config = MessageCommandConfig.getInstance();
        config.enabled.enable();
        config.messageRules.add(new MessageRule("", "/help"));
        config.messageRules.add(new MessageRule("[", "/help"));
        config.messageRules.add(new MessageRule("abc", "/say ${1}"));
        assert !MessageCommand.hasActiveRules();
        config.messageRules.add(new MessageRule("hello", "/help"));
        assert MessageCommand.hasActiveRules();
    }
}
