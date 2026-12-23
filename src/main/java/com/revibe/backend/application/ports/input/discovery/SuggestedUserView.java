package com.revibe.backend.application.ports.input.discovery;

import com.revibe.backend.application.ports.input.user.UserCardView;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * @param mutualCount
 *            cuántos de los que sigues le siguen; mutualUsers son unos pocos de ellos
 * @param sharedPlanTitle
 *            el último plan en el que estuvisteis los dos; null si ninguno
 */
public record SuggestedUserView(UserCardView user, SuggestionReason reason, long mutualCount,
        List<UserCardView> mutualUsers, long sharedPlanCount, @Nullable
        String sharedPlanTitle) {
}
