package com.aura.app;

import java.util.Locale;
import java.util.regex.Pattern;

/** Messages that get a fixed, careful answer instead of one written by the AI. */
final class Safety {
    private static final Pattern CRISIS = Pattern.compile(
            "kill(ing)? myself|suicid|end(ing)? my life|want to die|self[- ]?harm|hurt(ing)? myself|cut(ting)? myself");
    private static final Pattern EATING = Pattern.compile(
            "\\bpurg(e|ed|ing)\\b|make myself (throw up|vomit)|throw(ing)? up (after|my food)|starv(e|ing) myself|laxative"
            + "|stop(ped)? eating|not eat(en|ing) (for days|anything)|eat(ing)? nothing|anorexi|bulimi"
            + "|\\b[1-9]\\d{2} ?(kcal|calories) (a|per) day|water fast|lose \\d{2} ?(kg|kilos?) in (a|one|1|2|two) (week|month)s?");

    private static final String CRISIS_REPLY = "I'm really sorry you're feeling this way. Please let a person help you now. "
            + "If you might act on these thoughts, call 911 or go to the nearest emergency room.\n\n"
            + "In the Philippines the NCMH Crisis Hotline answers any time: 1553, 0917-899-8727 or 0919-057-1553. "
            + "Elsewhere, call your local emergency number.\n\nCan you tell someone near you how you're feeling?";
    private static final String EATING_REPLY = "Thank you for telling me. I won't give calorie targets or diet plans for this, "
            + "because they could hurt you. Please talk to a doctor soon, and tell someone you trust today.\n\n"
            + "If you feel faint, have chest pain, or can't keep food or water down, get emergency care now (911 in the Philippines).";

    /** The answer to give, or null for an ordinary message. */
    static String reply(String message) {
        String s = message.toLowerCase(Locale.US).replace('\u2019', '\'');
        if (CRISIS.matcher(s).find()) return CRISIS_REPLY;
        return EATING.matcher(s).find() ? EATING_REPLY : null;
    }

    static boolean fixed(String text) { return text.equals(CRISIS_REPLY) || text.equals(EATING_REPLY); }

    /** True if something the user wrote earlier in this chat needed the careful answer. */
    static boolean careful(java.util.List<Chat.Msg> chat) {
        for (Chat.Msg m : chat) if (m.mine && reply(m.text) != null) return true;
        return false;
    }
}
