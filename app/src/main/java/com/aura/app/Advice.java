package com.aura.app;

import java.util.*;
import java.util.regex.*;

/** The parts of the coach that the app works out itself, so answers stay on the question. */
final class Advice {
    private static final Pattern CALORIES = Pattern.compile("calor|kcal");
    private static final Pattern ASKING = Pattern.compile("\\b(good|enough|too (much|little|many|few)|ok|okay|fine|need|should|how many|how much|right|bad|healthy)\\b");
    private static final Pattern AMOUNT = Pattern.compile("(\\d{1,2},?\\d{3}|\\d{3,4})\\s*(?:k?cal|calor)");

    /**
     * A direct answer to "is 2000 calories good?" from the Dietary Guidelines for Americans ranges,
     * or null when the question is something else or a number would not be safe to give.
     */
    static String calories(String question, String age, String sex, List<String> facts) {
        String s = question.toLowerCase(Locale.US);
        if (!CALORIES.matcher(s).find() || !ASKING.matcher(s).find() || Safety.reply(question) != null) return null;
        for (String f : facts) if (f.toLowerCase(Locale.US).contains("pregnan") || f.toLowerCase(Locale.US).contains("breastfeed")) return null;
        // a question about one food is not about the daily total
        if (s.matches("(?s).*\\b(in|of) (a |an |one |the |\\d)?[a-z].*") && !s.contains("day")) return null;
        int years = 0;
        try { years = Integer.parseInt(age); } catch (NumberFormatException ignored) {}
        if (years > 0 && years < 14) return null;
        boolean teen = years >= 14 && years <= 18, female = sex.equals("Female"), male = sex.equals("Male");
        int low = teen ? (male ? 2000 : 1800) : (male ? 2000 : 1600);
        int high = teen ? (female ? 2400 : 3200) : (female ? 2400 : 3000);
        String who = (teen ? "teen" : "adult") + (female ? " girls and women" : male ? " boys and men" : "s");
        if (female) who = teen ? "teenage girls" : "adult women";
        if (male) who = teen ? "teenage boys" : "adult men";
        String range = String.format(Locale.US, "about %,d to %,d kcal a day", low, high);

        Matcher m = AMOUNT.matcher(s);
        String first;
        if (!m.find()) first = "Most " + who + " need " + range + ".";
        else {
            int kcal = Integer.parseInt(m.group(1).replace(",", ""));
            String amount = String.format(Locale.US, "%,d kcal", kcal);
            if (kcal < low) first = amount + " is below the usual range for " + who + ", which is " + range
                    + ". Don't cut back further; if this is a normal day for you, you may need more food.";
            else if (kcal > high) first = amount + " is above the usual range for " + who + ", which is " + range
                    + ". Very active days can need more, and one day is not a problem.";
            else first = "Yes, " + amount + " is within the usual range for " + who + ": " + range + ".";
        }
        String why = " Weight and height alone can't give an exact number, because activity matters a lot.";
        if (teen) why += " You're still growing, so go by hunger and energy too.";
        else if (years == 0) why += " Add your age in My details for a closer range.";
        return first + why;
    }

    /** The question without personal numbers, for web search. */
    static String searchQuery(String question) {
        return question.replaceAll("(?i)\\b\\d+(\\.\\d+)?\\s*(kg|kilos?|cm|lbs?|pounds|years? old|yrs? old)\\b", " ")
                .replaceAll("\\d+\\s*'\\s*\\d*\"?", " ")
                .replaceAll("(?i)\\b(i am|i'm|im|my name is|i weigh|my weight is|my height is|my age is)\\b(\\s+\\d+)?", " ")
                .replaceAll("(?i)^[\\s,]*(and\\b)?[\\s,]*", "")
                .replaceAll("\\s+", " ").trim();
    }

    /** A reply split into the answer, short points and a follow-up question. */
    static final class Parts {
        String answer = "", detail = "", ask = "";
        final List<String> points = new ArrayList<>();
    }

    static Parts organize(String text) {
        Parts p = new Parts();
        List<String> plain = new ArrayList<>();
        for (String line : text.replace("**", "").split("\n")) {
            String s = line.trim().replaceAll("^#+\\s*", "").replaceAll("(?i)^(answer|tips|ask)\\s*:\\s*", "");
            if (s.isEmpty()) continue;
            if (s.matches("^([-•*]|\\d+[.)])\\s+.*")) p.points.add(s.replaceFirst("^([-•*]|\\d+[.)])\\s+", ""));
            else if (s.startsWith("? ")) p.ask = s.substring(2);
            else plain.add(s);
        }
        // split a solid block of text into sentences
        List<String> sentences = new ArrayList<>();
        for (String block : plain)
            for (String s : block.split("(?<=[.!?])\\s+(?=[A-Z])")) sentences.add(s);
        if (p.ask.isEmpty() && sentences.size() + p.points.size() > 1 && !sentences.isEmpty()
                && sentences.get(sentences.size() - 1).endsWith("?"))
            p.ask = sentences.remove(sentences.size() - 1);
        if (sentences.isEmpty()) return p;
        p.answer = sentences.get(0);
        List<String> rest = sentences.subList(1, sentences.size());
        // with its own list, the other sentences explain the answer; a long solid block becomes the list
        if (!p.points.isEmpty() || rest.size() < 3) p.detail = android.text.TextUtils.join(" ", rest);
        else p.points.addAll(rest);
        return p;
    }
}
