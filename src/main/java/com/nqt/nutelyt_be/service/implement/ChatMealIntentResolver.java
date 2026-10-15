package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.constant.EatingContext;
import com.nqt.nutelyt_be.dataimport.service.FoodNameNormalizer;
import com.nqt.nutelyt_be.model.response.ChatMealIntent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import static com.nqt.nutelyt_be.model.response.ChatMealIntent.Type.*;

/** Recognizes common Vietnamese meal requests without asking the AI to invent catalog selectors. */
@Service
@RequiredArgsConstructor
public class ChatMealIntentResolver {
    private final FoodNameNormalizer normalizer;

    private static final String PERSON = "(?:toi|minh|em|anh|chi|chung toi)";
    private static final String TIME = "(?:hom nay|ngay mai|toi nay|trua nay|sang nay|chieu nay|bay gio|luc nay)";
    private static final Pattern PREFIX = Pattern.compile(
            "^(?:(?:" + TIME + "|xin chao|chao ban|ban oi|nutelyt oi|vui long|xin hay|hay)[,: ]+)+");
    private static final Pattern GENERAL_REQUEST = Pattern.compile(
            "^(?:(?:" + PERSON + ") )?(?:vi sao|tai sao|giai thich|khong|chua|dung|cam on|dong y|tiep tuc)\\b");
    private static final Pattern NEGATED = Pattern.compile("\\b(?:khong|chua|dung)(?: muon| can)? (?:an|nau|lam|goi y|tim)\\b");
    private static final Pattern HAVE_INGREDIENTS = Pattern.compile(
            "^(?:" + PERSON + " )?(?:dang )?(?:chi )?co (?!the\\b|nen\\b|can\\b|phai\\b)(.+)$");
    private static final Pattern INGREDIENT_MARKER = Pattern.compile(
            "\\bnguyen lieu(?: (?:la|gom|co))?\\s*[:=]?\\s*");
    private static final Pattern COOKING_REQUEST = Pattern.compile("\\b(?:nau|lam|che bien|goi y|de xuat|cong thuc)\\b");
    private static final Pattern HOME_COOKING = Pattern.compile("\\b(?:nau|lam|che bien|cong thuc)\\b");
    private static final Pattern WITH_INGREDIENTS = Pattern.compile(
            "\\b(?:voi|tu|bang|su dung|la(?!\\s+(?:gi|mon gi|mon nao)\\b))\\s+");
    private static final Pattern INGREDIENT_SUFFIX = Pattern.compile(
            "[, ]+(?:thi )?(?:co the )?(?:nau|lam|an) (?:duoc )?(?:mon )?(?:gi|nao)\\b.*$");
    private static final Pattern SEPARATOR = Pattern.compile("\\s*[,;/+&]\\s*|\\s+va\\s+");
    private static final Pattern RECOMMENDATION = Pattern.compile(
            "^(?:(?:" + PERSON + " )?(?:(?:muon|can|nen|co the) )?(?:an|nau|lam) (?:mon )?(?:gi|nao)\\b.*"
                    + "|(?:goi y|de xuat|tu van) (?:(?:cho|giup) " + PERSON + " )?"
                    + "(?:(?:mot|vai|cac|nhung) )?(?:(?:mon an|bua(?: an)?)(?: .*)?"
                    + "|mon(?: (?:gi|nao|ngon|lanh manh|tot cho|phu hop|de nau|don gian|giam can|tang can|giau|nhieu|it)\\b.*)?))$");
    private static final List<Pattern> DISH_PREFIXES = List.of(
            Pattern.compile("^(?:" + PERSON + " )?(?:(?:rat )?(?:muon|can|thich|dinh) )?"
                    + "(?:(?:tu|thu) )?(?:an|nau|lam|che bien) (?:mon )?(.+)$"),
            Pattern.compile("^(?:(?:ban|hay|vui long|xin) )*"
                    + "(?:(?:chi|huong dan|cho|tim|goi y) (?:(?:cho|giup) )?" + PERSON + " )?"
                    + "(?:cong thuc|cach) (?:(?:nau|lam|che bien) )?(?:mon )?(.+)$"),
            Pattern.compile("^(?:goi y|de xuat|tu van) (?:(?:(?:cho|giup) )?" + PERSON + " )?(?:mon )?(.+)$"));
    private static final List<Pattern> SUFFIXES = List.of(
            Pattern.compile("[, ]+(?:va )?(?:muon )?nau (?:tai|o) nha$"),
            Pattern.compile("[, ]+(?:(?:tai|o) (?:nha|quan)|(?:di )?an ngoai)$"),
            Pattern.compile("[, ]+(?:giup|cho) " + PERSON + "(?: voi)?$"),
            Pattern.compile("[, ]+(?:nhe|nha|a|voi|di|duoc khong|co duoc khong)$"),
            Pattern.compile("[, ]+" + TIME + "$"));
    private static final Set<String> GENERAL_REPLIES = Set.of(
            "co", "khong", "vang", "ok", "okay", "duoc", "dong y", "tiep tuc", "cam on", "xin chao",
            "chao", "vi sao", "tai sao", "mon nay", "mon do", "cong thuc", "nguyen lieu");
    private static final Pattern CONVERSATIONAL_WORD = Pattern.compile(
            "\\b(?:tôi|toi|mình|minh|bạn|ban|em|sao|gì|gi|nào|nao|không|khong|nên|nen|muốn|muon|có|co|"
                    + "nấu|nau|được|duoc|thích|thich|định|dinh|hãy|hay|giải thích|giai thich)\\b");
    private static final Pattern ACCENTS = Pattern.compile("\\p{M}+");

    public ChatMealIntent resolve(String message, EatingContext context) {
        String text = normalizer.normalize(message);
        if (text == null) return general(context);
        String original = text;
        text = trimPunctuation(text);
        var prefix = PREFIX.matcher(fold(text));
        if (prefix.find()) text = text.substring(prefix.end()).strip();
        String folded = fold(text);
        if (GENERAL_REPLIES.contains(folded) || GENERAL_REQUEST.matcher(folded).find()
                || NEGATED.matcher(folded).find()) return general(context);

        text = removeSuffixes(text);
        String ingredientText = ingredientText(text);
        if (ingredientText != null) {
            List<String> ingredients = ingredients(ingredientText);
            return ingredients.isEmpty() ? general(context)
                    : new ChatMealIntent(BY_INGREDIENTS, null, ingredients,
                            mealContext(context, EatingContext.HOME_RECOMMENDATION));
        }

        folded = fold(text);
        if (RECOMMENDATION.matcher(folded).matches()) {
            return new ChatMealIntent(RECOMMEND, null, List.of(),
                    mealContext(context, EatingContext.HOME_RECOMMENDATION));
        }

        for (Pattern pattern : DISH_PREFIXES) {
            var match = pattern.matcher(folded);
            if (!match.matches()) continue;
            String dish = removeSuffixes(text.substring(match.start(1)));
            if (!validDish(dish)) return general(context);
            EatingContext inferred = HOME_COOKING.matcher(fold(original)).find()
                    || fold(original).matches(".*\\b(?:tai|o) nha\\b.*") ? EatingContext.HOME_CUSTOM : null;
            if (fold(original).matches(".*\\b(?:an ngoai|o quan|tai quan)\\b.*")) inferred = EatingContext.EATING_OUT;
            return new ChatMealIntent(DISH, dish, List.of(), inferred == null ? context : inferred);
        }

        // A bare catalog name is useful, but conversational questions must not become recipe searches.
        if (!original.contains("?") && validDish(text) && text.split(" ").length <= 8) {
            return new ChatMealIntent(DISH, text, List.of(), context);
        }
        return general(context);
    }

    private String ingredientText(String text) {
        String folded = fold(text);
        var marker = INGREDIENT_MARKER.matcher(folded);
        if (marker.find() && (marker.start() == 0 || COOKING_REQUEST.matcher(folded).find())) {
            return text.substring(marker.end());
        }
        var have = HAVE_INGREDIENTS.matcher(folded);
        if (have.matches()) return text.substring(have.start(1));
        if (COOKING_REQUEST.matcher(folded).find()) {
            var with = WITH_INGREDIENTS.matcher(folded);
            if (with.find()) return text.substring(with.end());
        }
        return null;
    }

    private List<String> ingredients(String text) {
        text = removeSuffixes(text);
        var trailingQuestion = INGREDIENT_SUFFIX.matcher(fold(text));
        if (trailingQuestion.find()) text = text.substring(0, trailingQuestion.start()).strip();
        List<String> result = new ArrayList<>();
        var separators = SEPARATOR.matcher(fold(text));
        int start = 0;
        while (separators.find()) {
            result.add(text.substring(start, separators.start()).strip());
            start = separators.end();
        }
        result.add(text.substring(start).strip());
        if (result.size() > 30 || result.stream().anyMatch(value -> value.isBlank() || value.length() > 255
                || value.contains("?"))) return List.of();
        return List.copyOf(result);
    }

    private String removeSuffixes(String text) {
        String previous;
        do {
            previous = text;
            text = trimPunctuation(text);
            for (Pattern pattern : SUFFIXES) {
                var match = pattern.matcher(fold(text));
                if (match.find()) text = text.substring(0, match.start()).strip();
            }
        } while (!text.equals(previous));
        return text;
    }

    private boolean validDish(String dish) {
        return !dish.isBlank() && dish.length() <= 255 && dish.matches("[\\p{L}\\p{M}\\p{N} '’()\\-]+")
                && !GENERAL_REPLIES.contains(fold(dish)) && !CONVERSATIONAL_WORD.matcher(dish).find();
    }

    private String trimPunctuation(String text) {
        return text.replaceAll("^[\\s,.:!?]+|[\\s,.:!?]+$", "").strip();
    }

    private EatingContext mealContext(EatingContext context, EatingContext inferred) {
        if (context == EatingContext.EATING_OUT) return context;
        return inferred == null ? context : inferred;
    }

    private ChatMealIntent general(EatingContext context) {
        return new ChatMealIntent(GENERAL, null, List.of(), context);
    }

    private String fold(String text) {
        // Keep the same offsets as the NFC source so extracting names never removes Vietnamese letters.
        StringBuilder result = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char letter = text.charAt(i);
            String base = ACCENTS.matcher(Normalizer.normalize(String.valueOf(letter), Normalizer.Form.NFD))
                    .replaceAll("").replace('đ', 'd');
            result.append(base.length() == 1 ? base.charAt(0) : letter);
        }
        return result.toString();
    }
}
