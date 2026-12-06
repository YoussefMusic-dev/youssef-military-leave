package com.youssef.leave;

import android.view.View;

/** شاشة داخل التطبيق. */
interface Screen {
    View build();

    String title();

    /** إرجاع true إذا تعاملت الشاشة مع زر الرجوع. */
    boolean onBack();
}
