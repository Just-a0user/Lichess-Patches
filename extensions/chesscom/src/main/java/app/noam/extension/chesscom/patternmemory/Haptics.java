package app.noam.extension.chesscom.patternmemory;

import android.os.Build;
import android.view.HapticFeedbackConstants;
import android.view.View;

/** A short buzz for an answer, unless it is switched off here or in the phone's settings. */
final class Haptics {
    private Haptics() {}

    static void answer(View view, boolean right) {
        if (!CoachSettings.haptics()) return;
        view.performHapticFeedback(Build.VERSION.SDK_INT >= 30 ? right ? HapticFeedbackConstants.CONFIRM
            : HapticFeedbackConstants.REJECT : right ? HapticFeedbackConstants.VIRTUAL_KEY : HapticFeedbackConstants.LONG_PRESS);
    }
}
