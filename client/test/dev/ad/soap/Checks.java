package dev.ad.soap;

public class Checks {
    public static void main(String[] args) {
        ContinueWatching.Episode key = new ContinueWatching.Episode(1, 2, 3);
        ContinueWatching.Entry local = new ContinueWatching.Entry(key, 1, "Series", "", "", 180_000, 900_000, 200, false);
        ContinueWatching.Entry older = new ContinueWatching.Entry(key, 1, "Series", "", "", 130_000, 0, 100, true);
        ContinueWatching.Entry newer = new ContinueWatching.Entry(key, 1, "Series", "", "", 220_000, 0, 300, true);
        check(!local.accepts(older, 250) && local.accepts(newer, 250), "newer playback takes precedence");
        check(!local.accepts(newer, 150), "an in-flight refresh preserves local progress");
        check(!local.removed(400).accepts(newer, 450), "an older server row cannot restore a removed episode");
        check(newer.withKnownDuration(local).duration() == 900_000, "keep duration measured on the player");
        check(Data.norm("Ёлки 2: Новый год!").equals(Data.norm("елки 2 новый год")), "norm folds case, ё and punctuation");
        check(!Data.norm("11.22.63").equals(Data.norm("11.22.64")), "norm keeps digits");
        check(Playback.translateName(4).equals("Перевод") && Playback.translateName(9).equals("Вариант 9"), "translate names");
        check(Playback.score(4, 1, 4, 0) > Playback.score(3, 3, 4, 0), "wanted translate beats quality");
        check(Playback.score(4, 3, 4, 0) > Playback.score(4, 4, 4, 0), "UltraHD only when picked");
        check(Playback.score(4, 4, 4, 4) > Playback.score(4, 3, 4, 4), "picked UltraHD wins");
        check(Playback.score(4, 1, 4, 1) > Playback.score(4, 2, 4, 1), "picked SD wins");
        check(Playback.score(4, 3, 4, 1) > Playback.score(4, 4, 4, 1), "nearest above the picked quality");
        check(Playback.qualityName(3).equals("FullHD") && Playback.qualityName(0).equals("—"), "quality names");
        check(Update.build("v0.1.12") == 12 && Update.build("v1") == -1 && Update.build("") == -1, "release tag build number");
        check(HomeScreen.episodes(2).equals("2 серии") && HomeScreen.episodes(5).equals("5 серий")
            && HomeScreen.episodes(11).equals("11 серий") && HomeScreen.episodes(21).equals("21 серия"), "episode count plural");
        check(Data.plural(1, "комментарий", "комментария", "комментариев").equals("1 комментарий")
            && Data.plural(3, "комментарий", "комментария", "комментариев").equals("3 комментария")
            && Data.plural(112, "комментарий", "комментария", "комментариев").equals("112 комментариев"), "comment count plural");
        java.util.List<String> threaded = new java.util.ArrayList<>();
        Data.thread(java.util.List.of("1:0", "2:0", "3:1", "4:3", "5:9", "6:6"), c -> c.split(":")[0], c -> c.split(":")[1],
            (c, depth) -> threaded.add(c.split(":")[0] + "/" + depth));
        check(threaded.equals(java.util.List.of("1/0", "3/1", "4/2", "2/0", "5/0", "6/0")), "replies follow their parent, orphans and self-replies are roots");
        check(HomeScreen.order("").equals(java.util.List.of(HomeScreen.ROWS)), "default home order");
        java.util.List<String> order = HomeScreen.order("Скоро,Недавние,Скоро,Старая строка");
        check(order.size() == HomeScreen.ROWS.length && order.get(0).equals("Скоро") && order.get(1).equals("Недавние")
            && order.get(2).equals("Новые серии"), "saved home order keeps known rows once and appends new ones");
        System.out.println("client checks ok");
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }
}
