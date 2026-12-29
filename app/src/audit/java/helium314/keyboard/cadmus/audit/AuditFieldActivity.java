// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus.audit;

import android.app.Activity;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.LinearLayout;

/**
 * Only in the audit build: a text field of its own, so random taps type into nothing of the user's.
 * It runs in a process of its own, so that for both keyboards the field is another process.
 */
public final class AuditFieldActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setFitsSystemWindows(true);
        EditText field = new EditText(this);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_AUTO_CORRECT
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        field.setGravity(Gravity.TOP);
        field.setSaveEnabled(false);
        field.setCursorVisible(false); // no blinking: every frame of this window then comes from the text
        root.addView(field, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 600));
        setContentView(root);
        field.requestFocus();
    }
}
