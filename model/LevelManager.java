package model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Random;

public class LevelManager {

    public static final int TOTAL_PARKS = 15;
    public static final int PARKS_PER_TIER = 3;
    public static final int ROAD_TOP = 245;
    public static final int ROAD_BOTTOM = 345;

    private int currentPark;
    private String lastMathCategory;
    private String lastWordCategory;
    private Random rnd;

    public LevelManager() {
        this.rnd = new Random();
        this.currentPark = 1;
        this.lastMathCategory = "";
        this.lastWordCategory = "";
    }

    public void resetToFirstPark() {
        currentPark = 1;
        lastMathCategory = "";
        lastWordCategory = "";
    }

    public int getCurrentPark() {
        return currentPark;
    }

    public boolean hasNextPark() {
        return currentPark < TOTAL_PARKS;
    }

    public void nextPark() {
        if (hasNextPark()) {
            currentPark++;
        }
    }

    public int getTier(int parkNumber) {
        return (parkNumber - 1) / PARKS_PER_TIER + 1;
    }

    public int getTimeLimit(String category, int tier, int wordLength) {
        int base = 40;

        if (category.equals("Toplama") || category.equals("Çıkarma")) {
            base = 45;
        } else if (category.equals("Çarpma") || category.equals("Bölme")) {
            base = 50;
        } else if (category.equals("Karma")) {
            base = 60;
        } else if (category.equals("Harf")) {
            base = 30;
        } else if (category.equals("Kelime")) {
            base = 40 + Math.max(0, wordLength - 3) * 5;
        } else if (category.equals("Yazım") || category.equals("Hata Avı")) {
            base = 40;
        }

        int tierBonus = (3 - tier) * 5;
        return base + tierBonus;
    }

    public LevelData generatePark(int parkNumber, int fieldWidth, int fieldHeight, int hudHeight) {
        int tier = getTier(parkNumber);
        boolean isMath = (parkNumber % 2 == 1);

        ArrayList<String> categories = new ArrayList<>();
        if (isMath) {
            categories.add("Toplama");
            if (tier >= 2) {
                categories.add("Çıkarma");
            }
            if (tier >= 3) {
                categories.add("Çarpma");
            }
            if (tier >= 4) {
                categories.add("Bölme");
                categories.add("Karma");
            }
        } else {
            categories.add("Harf");
            categories.add("Kelime");
            if (tier >= 3) {
                categories.add("Yazım");
            }
            if (tier >= 4) {
                categories.add("Hata Avı");
            }
        }

        Collections.shuffle(categories, rnd);

        String lastCategory = isMath ? lastMathCategory : lastWordCategory;
        String category = categories.get(0);

        for (String c : categories) {
            if (!c.equals(lastCategory)) {
                category = c;
                break;
            }
        }

        if (isMath) {
            lastMathCategory = category;
        } else {
            lastWordCategory = category;
        }

        ArrayList<TrashItem> trashItems = new ArrayList<>();
        TrashType[] types = TrashType.values();
        String mode = "";
        String missionTitle = "";
        String missionDescription = "";
        int targetValue = 0;
        String targetWord = "";
        int targetCount = 0;

        if (category.equals("Toplama")) {
            mode = "MATH";
            int minTarget = (tier == 1) ? 10 : (tier == 2 ? 12 : 15);
            int maxTarget = (tier == 1) ? 15 : (tier == 2 ? 18 : 25);
            int maxNum = (tier <= 2) ? 9 : 12;
            int totalNumbers = (tier == 5) ? 7 : 6;

            targetValue = minTarget + rnd.nextInt(maxTarget - minTarget + 1);
            missionTitle = "Toplama Görevi";
            missionDescription = pick(
                    "Yerdeki sayıları + ile toplayarak sonucu " + targetValue + " yap!",
                    "Hangi sayıları toplarsan " + targetValue + " eder? Atıklardan bul!",
                    "Sayıları ve + işaretini topla, toplam " + targetValue + " olsun!");

            boolean useThree = (tier >= 3 && rnd.nextBoolean()) || (targetValue > maxNum * 2);
            ArrayList<Integer> nums = new ArrayList<>();

            if (useThree) {
                int minA = Math.max(1, targetValue - 2 * maxNum);
                int maxA = Math.min(maxNum, targetValue - 2);
                int a = minA + rnd.nextInt(maxA - minA + 1);
                int rem = targetValue - a;
                int minB = Math.max(1, rem - maxNum);
                int maxB = Math.min(maxNum, rem - 1);
                int b = minB + rnd.nextInt(maxB - minB + 1);
                int c = rem - b;
                nums.add(a);
                nums.add(b);
                nums.add(c);
            } else {
                int minA = Math.max(1, targetValue - maxNum);
                int maxA = Math.min(maxNum, targetValue - 1);
                int a = minA + rnd.nextInt(maxA - minA + 1);
                int b = targetValue - a;
                nums.add(a);
                nums.add(b);
            }

            while (nums.size() < totalNumbers) {
                nums.add(1 + rnd.nextInt(maxNum));
            }

            for (int n : nums) {
                trashItems.add(new TrashItem(0, 0, "" + n, types[trashItems.size() % 4], false, "NUMBER", n));
            }
            for (int i = 0; i < 2; i++) {
                trashItems.add(new TrashItem(0, 0, "+", types[trashItems.size() % 4], false, "OPERATOR", 0));
            }

        } else if (category.equals("Çıkarma")) {
            mode = "MATH";
            int minTarget = (tier == 2) ? 3 : 5;
            int maxTarget = (tier == 2) ? 8 : 12;
            int totalNumbers = (tier == 5) ? 7 : 6;

            targetValue = minTarget + rnd.nextInt(maxTarget - minTarget + 1);
            missionTitle = "Çıkarma Görevi";
            missionDescription = pick(
                    "Büyük sayıdan küçüğü çıkararak sonucu " + targetValue + " yap!",
                    "Hangi sayıdan hangisini çıkarırsan " + targetValue + " kalır? Bul!",
                    "Sayıları ve - işaretini topla, sonuç " + targetValue + " olsun!");

            boolean useThree = (tier >= 3 && rnd.nextBoolean());
            ArrayList<Integer> nums = new ArrayList<>();

            if (useThree) {
                int maxTotalSub = 20 - targetValue;
                int totalSub = 2 + rnd.nextInt(maxTotalSub - 1);
                int b = 1 + rnd.nextInt(totalSub - 1);
                int c = totalSub - b;
                int a = targetValue + totalSub;
                nums.add(a);
                nums.add(b);
                nums.add(c);
            } else {
                int b = 1 + rnd.nextInt(20 - targetValue);
                int a = targetValue + b;
                nums.add(a);
                nums.add(b);
            }

            while (nums.size() < totalNumbers) {
                nums.add(1 + rnd.nextInt(20));
            }

            for (int n : nums) {
                trashItems.add(new TrashItem(0, 0, "" + n, types[trashItems.size() % 4], false, "NUMBER", n));
            }
            for (int i = 0; i < 2; i++) {
                trashItems.add(new TrashItem(0, 0, "-", types[trashItems.size() % 4], false, "OPERATOR", 0));
            }

        } else if (category.equals("Çarpma")) {
            mode = "MATH";
            int[] targetOptions = (tier == 3) ? new int[]{12, 18, 24} : new int[]{24, 30, 36, 48};
            int totalNumbers = (tier == 5) ? 7 : 6;

            targetValue = targetOptions[rnd.nextInt(targetOptions.length)];
            missionTitle = "Çarpma Görevi";
            missionDescription = pick(
                    "Sayıları x ile çarparak sonucu " + targetValue + " yap!",
                    "Hangi sayıları çarparsan " + targetValue + " eder? Atıklardan bul!",
                    "Sayıları ve x işaretini topla, çarpım " + targetValue + " olsun!");

            boolean useThree = rnd.nextBoolean();
            ArrayList<Integer> nums = new ArrayList<>();

            if (useThree) {
                ArrayList<int[]> triples = new ArrayList<>();
                for (int a = 2; a <= 9; a++) {
                    for (int b = a; b <= 9; b++) {
                        for (int c = b; c <= 9; c++) {
                            if (a * b * c == targetValue) {
                                triples.add(new int[]{a, b, c});
                            }
                        }
                    }
                }
                int[] chosen = triples.get(rnd.nextInt(triples.size()));
                nums.add(chosen[0]);
                nums.add(chosen[1]);
                nums.add(chosen[2]);
            } else {
                ArrayList<int[]> pairs = new ArrayList<>();
                for (int a = 2; a <= 9; a++) {
                    if (targetValue % a == 0) {
                        int b = targetValue / a;
                        if (b >= a && b <= 9) {
                            pairs.add(new int[]{a, b});
                        }
                    }
                }
                int[] chosen = pairs.get(rnd.nextInt(pairs.size()));
                nums.add(chosen[0]);
                nums.add(chosen[1]);
            }

            while (nums.size() < totalNumbers) {
                nums.add(2 + rnd.nextInt(8));
            }

            for (int n : nums) {
                trashItems.add(new TrashItem(0, 0, "" + n, types[trashItems.size() % 4], false, "NUMBER", n));
            }
            for (int i = 0; i < 2; i++) {
                trashItems.add(new TrashItem(0, 0, "x", types[trashItems.size() % 4], false, "OPERATOR", 0));
            }

        } else if (category.equals("Bölme")) {
            mode = "MATH";
            int totalNumbers = (tier == 5) ? 7 : 6;

            targetValue = 2 + rnd.nextInt(8);
            missionTitle = "Bölme Görevi";
            missionDescription = pick(
                    "Sayıları : ile bölerek sonucu " + targetValue + " yap! Tam bölünsün.",
                    "Hangi sayıyı neye bölersen " + targetValue + " çıkar? Atıklardan bul!",
                    "Sayıları ve : işaretini topla, bölüm " + targetValue + " olsun!");

            boolean useThree = rnd.nextBoolean();
            ArrayList<Integer> nums = new ArrayList<>();

            if (useThree) {
                int b = 2 + rnd.nextInt(2);
                int c = 2 + rnd.nextInt(2);
                int a = targetValue * b * c;
                nums.add(a);
                nums.add(b);
                nums.add(c);
            } else {
                int divisor = 2 + rnd.nextInt(8);
                int dividend = targetValue * divisor;
                nums.add(dividend);
                nums.add(divisor);
            }

            while (nums.size() < totalNumbers) {
                nums.add(2 + rnd.nextInt(19));
            }

            for (int n : nums) {
                trashItems.add(new TrashItem(0, 0, "" + n, types[trashItems.size() % 4], false, "NUMBER", n));
            }
            for (int i = 0; i < 2; i++) {
                trashItems.add(new TrashItem(0, 0, ":", types[trashItems.size() % 4], false, "OPERATOR", 0));
            }

        } else if (category.equals("Karma")) {
            mode = "MATH";
            int totalNumbers = (tier == 5) ? 7 : 6;

            targetValue = 10 + rnd.nextInt(11);
            missionTitle = "Karışık İşlem";
            missionDescription = pick(
                    "+ - x : işaretlerinden istediğini kullan, sonuç " + targetValue + " olsun!",
                    "Sayıları dilediğin işaretlerle birleştir, sonucu " + targetValue + " yap!",
                    "İstediğin işlemleri yap, " + targetValue + " sonucuna ulaş!");

            boolean useThree = rnd.nextBoolean();
            ArrayList<Integer> nums = new ArrayList<>();

            if (useThree) {
                int a = 2 + rnd.nextInt(4);
                int b = 2 + rnd.nextInt(4);
                int prod = a * b;
                nums.add(a);
                nums.add(b);
                if (prod < targetValue) {
                    nums.add(targetValue - prod);
                } else if (prod > targetValue) {
                    nums.add(prod - targetValue);
                }
            } else {
                int a = 2 + rnd.nextInt(targetValue - 3);
                int b = targetValue - a;
                nums.add(a);
                nums.add(b);
            }

            while (nums.size() < totalNumbers) {
                nums.add(1 + rnd.nextInt(15));
            }

            for (int n : nums) {
                trashItems.add(new TrashItem(0, 0, "" + n, types[trashItems.size() % 4], false, "NUMBER", n));
            }
            String[] ops = {"+", "-", "x", ":"};
            for (String op : ops) {
                trashItems.add(new TrashItem(0, 0, op, types[trashItems.size() % 4], false, "OPERATOR", 0));
            }

        } else if (category.equals("Harf")) {
            mode = "WORD";
            missionTitle = "Harf Avı";
            String[] letterTask = makeLetterTask();
            targetWord = letterTask[0];
            missionDescription = letterTask[1];

            ArrayList<String> used = new ArrayList<>();
            trashItems.add(new TrashItem(0, 0, targetWord, types[trashItems.size() % 4], true, "LETTER", 0));
            used.add(targetWord);

            while (used.size() < 6) {
                String ch = "" + TrashItem.ALPHABET.charAt(rnd.nextInt(TrashItem.ALPHABET.length()));
                if (!used.contains(ch)) {
                    used.add(ch);
                    trashItems.add(new TrashItem(0, 0, ch, types[trashItems.size() % 4], false, "LETTER", 0));
                }
            }

        } else if (category.equals("Kelime")) {
            mode = "WORD";
            int length = (tier == 1) ? 3 : (tier <= 3 ? 4 : 5);
            String[] wordTask = makeWordTask(length);
            targetWord = wordTask[0];
            missionTitle = wordTask[1];
            missionDescription = wordTask[2];

            ArrayList<String> used = new ArrayList<>();
            for (int i = 0; i < targetWord.length(); i++) {
                String ch = "" + targetWord.charAt(i);
                trashItems.add(new TrashItem(0, 0, ch, types[trashItems.size() % 4], true, "LETTER", 0));
                if (!used.contains(ch)) {
                    used.add(ch);
                }
            }

            int distractorCount = 0;
            while (distractorCount < 4) {
                String ch = "" + TrashItem.ALPHABET.charAt(rnd.nextInt(TrashItem.ALPHABET.length()));
                if (!targetWord.contains(ch) && !used.contains(ch)) {
                    used.add(ch);
                    trashItems.add(new TrashItem(0, 0, ch, types[trashItems.size() % 4], false, "LETTER", 0));
                    distractorCount++;
                }
            }

        } else if (category.equals("Yazım") || category.equals("Hata Avı")) {
            mode = "PICK";
            boolean isYazim = category.equals("Yazım");
            targetCount = 3;
            missionTitle = isYazim ? "Yazım Görevi" : "Hata Avı";
            missionDescription = isYazim
                    ? pick("Doğru yazılmış 3 kelimeyi bul ve topla!",
                           "Yazımı doğru olan 3 kelimeyi topla, yanlışları bırak!")
                    : pick("Yanlış yazılmış 3 kelimeyi bul ve topla!",
                           "Yazım hatası olan 3 kelimeyi yakala, doğruları bırak!");

            ArrayList<String> spellingPool = new ArrayList<>();
            spellingPool.add("Yalnız/Yalnış");
            spellingPool.add("Herkes/Herkez");
            spellingPool.add("Sürpriz/Süpriz");
            spellingPool.add("Şoför/Şöför");
            spellingPool.add("Kirpik/Kiprik");
            spellingPool.add("Eşofman/Eşortman");
            spellingPool.add("Kibrit/Kiprit");
            spellingPool.add("Yanlış/Yanlız");
            spellingPool.add("Orkestra/Okestra");
            spellingPool.add("Tıraş/Traş");

            Collections.shuffle(spellingPool, rnd);

            for (int i = 0; i < 3; i++) {
                String[] pair = spellingPool.get(i).split("/");
                String correctWord = pair[0];
                String wrongWord = pair[1];
                trashItems.add(new TrashItem(0, 0, correctWord, types[trashItems.size() % 4], isYazim, "WORD", 0));
                trashItems.add(new TrashItem(0, 0, wrongWord, types[trashItems.size() % 4], !isYazim, "WORD", 0));
            }
        }

        Collections.shuffle(trashItems, rnd);

        ArrayList<TrashItem> placed = new ArrayList<>();
        int minY = hudHeight + 80;

        for (TrashItem item : trashItems) {
            int maxX = fieldWidth - item.getWidth() - 10;
            int maxY = fieldHeight - item.getHeight() - 10;

            for (int attempt = 0; attempt < 500; attempt++) {
                int rx = 10 + rnd.nextInt(Math.max(1, maxX - 10 + 1));
                int ry = minY + rnd.nextInt(Math.max(1, maxY - minY + 1));

                if (ry + item.getHeight() > ROAD_TOP && ry < ROAD_BOTTOM) {
                    continue;
                }

                item.setPosition(rx, ry);

                boolean overlaps = false;
                for (TrashItem other : placed) {
                    if (item.getBounds().intersects(other.getBounds())) {
                        overlaps = true;
                        break;
                    }
                }

                if (!overlaps) {
                    break;
                }
            }

            placed.add(item);
        }

        return new LevelData(
                parkNumber,
                tier,
                category,
                mode,
                missionTitle,
                missionDescription,
                targetValue,
                targetWord,
                targetCount,
                trashItems
        );
    }

    private String pick(String... options) {
        return options[rnd.nextInt(options.length)];
    }

    private String[] makeLetterTask() {
        String abc = TrashItem.ALPHABET;
        int type = rnd.nextInt(4);
        if (type == 0) {
            int idx = rnd.nextInt(abc.length() - 1);
            return new String[]{"" + abc.charAt(idx + 1),
                "Alfabede " + abc.charAt(idx) + " harfinden hemen sonra gelen harfi bul!"};
        }
        if (type == 1) {
            int idx = 1 + rnd.nextInt(abc.length() - 1);
            return new String[]{"" + abc.charAt(idx - 1),
                "Alfabede " + abc.charAt(idx) + " harfinden hemen önce gelen harfi bul!"};
        }
        String[] words = {"ELMA", "KEDİ", "GÜNEŞ", "BALIK", "ÇİÇEK", "ŞEMSİYE", "ÜZÜM", "OKUL",
            "İNEK", "ZÜRAFA", "PORTAKAL", "HAVUÇ", "TAVŞAN", "ÖRDEK", "YILDIZ", "LİMON"};
        String word = words[rnd.nextInt(words.length)];
        if (type == 2) {
            return new String[]{"" + word.charAt(0),
                word + " kelimesi hangi harfle başlıyor? O harfi bul!"};
        }
        return new String[]{"" + word.charAt(word.length() - 1),
            word + " kelimesinin son harfi hangisi? O harfi bul!"};
    }

    private String[] makeWordTask(int length) {
        ArrayList<String[]> pool = new ArrayList<>();
        if (length == 3) {
            pool.add(new String[]{"ARI", "Çiçekten çiçeğe uçup bal yapan böceği bul!"});
            pool.add(new String[]{"KUŞ", "Kanatlarıyla uçan, cik cik öten hayvanı bul!"});
            pool.add(new String[]{"GÖL", "Ördeklerin yüzdüğü, etrafı karayla çevrili suyu bul!"});
            pool.add(new String[]{"NAR", "İçi kırmızı tanelerle dolu meyveyi bul!"});
            pool.add(new String[]{"AYI", "Kışın mağarasında uzun uykuya yatan iri hayvanı bul!"});
            pool.add(new String[]{"SÜT", "İnekten gelen beyaz içeceğin adını bul!"});
            pool.add(new String[]{"GÜL", "Dikenli sapı olan, güzel kokulu çiçeği bul!"});
            pool.add(new String[]{"KAR", "Kışın gökyüzünden yağan beyaz taneleri bul!"});
            pool.add(new String[]{"DAĞ", "Tepesi karlı, çok yüksek yeryüzü şeklini bul!"});
            pool.add(new String[]{"BAL", "Arıların yaptığı tatlı yiyeceği bul!"});
            pool.add(new String[]{"TUZ", "Yemeklere lezzet veren beyaz taneleri bul!"});
        } else if (length == 4) {
            pool.add(new String[]{"KEDİ", "Miyav diye ses çıkaran tüylü hayvanı bul!"});
            pool.add(new String[]{"İNEK", "Möö diye ses çıkaran, bize süt veren hayvanı bul!"});
            pool.add(new String[]{"KUZU", "Koyunun yavrusunun adını bul!"});
            pool.add(new String[]{"AĞAÇ", "Gövdesi, dalları ve yaprakları olan büyük bitkiyi bul!"});
            pool.add(new String[]{"ELMA", "Kırmızı ya da yeşil olabilen, ağaçta yetişen meyveyi bul!"});
            pool.add(new String[]{"DERE", "Şırıl şırıl akan küçük suyun adını bul!"});
            pool.add(new String[]{"KAYA", "Dağlarda bulunan çok sert ve büyük taşı bul!"});
            pool.add(new String[]{"GECE", "GÜNDÜZ kelimesinin zıt anlamlısını bul!"});
            pool.add(new String[]{"UZUN", "KISA kelimesinin zıt anlamlısını bul!"});
            pool.add(new String[]{"ESKİ", "YENİ kelimesinin zıt anlamlısını bul!"});
            pool.add(new String[]{"AÇIK", "KAPALI kelimesinin zıt anlamlısını bul!"});
        } else {
            pool.add(new String[]{"ASLAN", "Kükreyen, ormanlar kralı denen hayvanı bul!"});
            pool.add(new String[]{"KÖPEK", "Hav hav diye havlayan hayvanı bul!"});
            pool.add(new String[]{"ÖRDEK", "Vak vak diye ses çıkaran, gölde yüzen kuşu bul!"});
            pool.add(new String[]{"KOYUN", "Meee diye meleyen, yününden kazak yapılan hayvanı bul!"});
            pool.add(new String[]{"BALIK", "Suda yaşayan, yüzgeçleriyle yüzen hayvanı bul!"});
            pool.add(new String[]{"GÜNEŞ", "Gündüz gökyüzünde parlayıp bizi ısıtan yıldızı bul!"});
            pool.add(new String[]{"BULUT", "Gökyüzünde süzülen, yağmur getiren beyaz kümeyi bul!"});
            pool.add(new String[]{"ORMAN", "Çok sayıda ağacın bir arada olduğu yeri bul!"});
            pool.add(new String[]{"DENİZ", "Dalgaları olan, tuzlu ve çok büyük suyu bul!"});
            pool.add(new String[]{"TOHUM", "Toprağa ekilince filizlenip bitki olan taneyi bul!"});
            pool.add(new String[]{"SOĞUK", "SICAK kelimesinin zıt anlamlısını bul!"});
            pool.add(new String[]{"BÜYÜK", "KÜÇÜK kelimesinin zıt anlamlısını bul!"});
        }

        String[] spelled;
        if (length == 3) {
            spelled = new String[]{"ARI", "KUŞ", "GÖL", "DAL", "DAĞ", "NAR"};
        } else if (length == 4) {
            spelled = new String[]{"DOĞA", "AĞAÇ", "DERE", "KAYA"};
        } else {
            spelled = new String[]{"ÇEVRE", "ORMAN", "TOHUM", "ÇİÇEK", "BULUT", "DENİZ"};
        }

        if (rnd.nextInt(10) < 7) {
            String[] riddle = pool.get(rnd.nextInt(pool.size()));
            return new String[]{riddle[0], "Bilmece", riddle[1]};
        }
        String word = spelled[rnd.nextInt(spelled.length)];
        return new String[]{word, "Kelime Kur", pick(
                "Harfleri sırayla toplayarak " + word + " kelimesini yaz!",
                "Yerdeki harflerle " + word + " kelimesini kur!")};
    }

    public LevelData getCurrentPark(int fieldWidth, int fieldHeight, int hudHeight) {
        return generatePark(currentPark, fieldWidth, fieldHeight, hudHeight);
    }
}