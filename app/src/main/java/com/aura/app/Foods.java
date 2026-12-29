package com.aura.app;

import java.util.*;

/** Built-in foods. Values are approximate averages; home recipes vary a lot. */
final class Foods {
    static final class Food {
        final String name; final double kcal, protein, piece, cup, serving; final String[] aliases;
        /** kcal and protein are per 100 g; piece and cup are grams (0 if not used). */
        Food(String name, double kcal, double protein, double piece, double cup, double serving, String... aliases) {
            this.name = name; this.kcal = kcal; this.protein = protein;
            this.piece = piece; this.cup = cup; this.serving = serving; this.aliases = aliases;
        }
        FoodLog.Entry entry(double grams) {
            return new FoodLog.Entry(name, grams, kcal * grams / 100, protein * grams / 100);
        }
    }

    private static Food f(String name, double kcal, double protein, double piece, double cup, double serving, String... aliases) {
        return new Food(name, kcal, protein, piece, cup, serving, aliases);
    }

    static final List<Food> ALL = Collections.unmodifiableList(Arrays.asList(
        f("White rice, cooked", 130, 2.7, 0, 158, 158, "rice", "white rice", "cooked rice", "cooked white rice", "kanin"),
        f("Chicken breast, cooked", 165, 31, 0, 140, 100, "chicken", "chicken breast", "chicken meat", "cooked chicken", "cooked chicken breast"),
        f("Pork, cooked", 242, 27, 0, 0, 100, "pork", "pork meat", "meat pork", "cooked pork"),
        f("Beef, lean cooked", 217, 26, 0, 0, 100, "beef", "lean beef", "beef meat", "meat beef", "cooked beef"),
        f("Egg, whole", 143, 12.6, 50, 243, 50, "egg", "eggs", "whole egg", "whole eggs", "boiled egg", "boiled eggs", "itlog"),
        f("Tilapia, cooked", 128, 26, 0, 0, 100, "tilapia"),
        f("Century tuna, canned", 113, 25, 0, 0, 140, "century tuna", "canned tuna", "tuna"),
        f("Milk, whole", 61, 3.2, 0, 244, 244, "milk", "whole milk"),
        f("Bread, white", 265, 9, 29, 0, 29, "bread", "white bread", "toast"),
        f("Oats, dry", 389, 16.9, 0, 81, 40, "oats", "dry oats"),
        f("Banana", 89, 1.1, 118, 0, 118, "banana", "bananas", "saging"),
        f("Apple", 52, 0.3, 182, 0, 182, "apple", "apples"),
        f("Potato, boiled", 87, 1.9, 150, 156, 150, "potato", "potatoes", "boiled potato", "boiled potatoes"),
        f("Tofu, firm", 144, 17, 0, 252, 100, "tofu", "firm tofu", "tokwa"),
        f("Peanuts", 567, 26, 0, 146, 28, "peanut", "peanuts"),
        f("Chicken adobo", 195, 19, 0, 200, 150, "chicken adobo", "adobong manok", "adobo"),
        f("Pork adobo", 270, 17, 0, 200, 150, "pork adobo", "adobong baboy"),
        f("Pork sinigang", 80, 5, 0, 240, 350, "sinigang", "pork sinigang", "sinigang na baboy"),
        f("Chicken tinola", 60, 7, 0, 240, 350, "tinola", "chicken tinola", "tinolang manok"),
        f("Pancit canton", 170, 6, 0, 160, 200, "pancit", "pancit canton"),
        f("Pancit bihon", 150, 5, 0, 160, 200, "bihon", "pancit bihon"),
        f("Pandesal", 310, 9, 35, 0, 35, "pandesal"),
        f("Bangus, cooked", 190, 24, 0, 0, 120, "bangus", "milkfish"),
        f("Galunggong, fried", 220, 27, 80, 0, 80, "galunggong", "fried galunggong"),
        f("Lumpiang shanghai", 300, 12, 25, 0, 100, "lumpia", "lumpiang shanghai", "shanghai"),
        f("Pork sisig", 320, 18, 0, 0, 150, "sisig", "pork sisig"),
        f("Lechon kawali", 420, 21, 0, 0, 100, "lechon kawali"),
        f("Tocino", 280, 17, 0, 0, 100, "tocino"),
        f("Longganisa", 330, 15, 45, 0, 90, "longganisa", "longanisa"),
        f("Beef tapa", 250, 28, 0, 0, 100, "tapa", "beef tapa"),
        f("Fried egg", 196, 13.6, 46, 0, 46, "fried egg", "fried eggs"),
        f("Fried rice", 170, 4, 0, 160, 200, "fried rice", "sinangag", "garlic rice"),
        f("Brown rice, cooked", 112, 2.6, 0, 195, 195, "brown rice"),
        f("Arroz caldo", 80, 5, 0, 240, 300, "arroz caldo", "lugaw with chicken"),
        f("Kare-kare", 170, 10, 0, 240, 250, "kare kare", "kare-kare"),
        f("Monggo guisado", 100, 6, 0, 240, 240, "monggo", "munggo", "monggo guisado"),
        f("Menudo", 150, 11, 0, 240, 200, "menudo"),
        f("Sweet potato, boiled", 86, 1.6, 150, 200, 150, "camote", "sweet potato"),
        f("Mango, ripe", 60, 0.8, 200, 165, 200, "mango", "mangoes", "mangga")));

    /** The user's own foods win over built-in ones. */
    static Food find(String name, List<Food> own) {
        String n = name.trim();
        for (List<Food> list : Arrays.asList(own, ALL))
            for (Food f : list) {
                if (f.name.equalsIgnoreCase(n)) return f;
                for (String alias : f.aliases) if (alias.equalsIgnoreCase(n)) return f;
            }
        return null;
    }
}
