/*
 * Copyright (C) 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.android.launcher3;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Shared selection state for the two multi-select entry points: home edit mode ({@link
 * MultiSelectController}, keyed by workspace item id) and the app drawer ({@code DrawerSelect},
 * keyed by app). Insertion order is preserved, which is the badge numbering order on the home
 * screen. The entry points keep their own actions (home group/move/remove work on workspace
 * items; drawer hide/lock/group/uninstall work on apps), only the selection bookkeeping and the
 * group-merge helper live here so the two cannot drift apart.
 */
public final class MultiSelectState<T> {

    private final LinkedHashSet<T> mSelected = new LinkedHashSet<>();

    /** Toggles {@code item}; returns whether it is selected afterwards. */
    public boolean toggle(T item) {
        if (mSelected.remove(item)) {
            return false;
        }
        mSelected.add(item);
        return true;
    }

    public void select(T item) {
        mSelected.add(item);
    }

    public void selectAll(Collection<? extends T> items) {
        mSelected.addAll(items);
    }

    public void deselect(T item) {
        mSelected.remove(item);
    }

    public void removeAll(Collection<?> items) {
        mSelected.removeAll(items);
    }

    public void clear() {
        mSelected.clear();
    }

    public boolean contains(T item) {
        return mSelected.contains(item);
    }

    public int size() {
        return mSelected.size();
    }

    public boolean isEmpty() {
        return mSelected.isEmpty();
    }

    /** Selected items in the order they were selected. */
    public List<T> snapshot() {
        return new ArrayList<>(mSelected);
    }

    /** 1-based position of {@code item} in selection order, or 0 when not selected. */
    public int numberOf(T item) {
        int number = 0;
        for (T selected : mSelected) {
            number++;
            if (selected.equals(item)) {
                return number;
            }
        }
        return 0;
    }

    /**
     * Merges {@code additions} into {@code existing} for a group action, keeping first-seen order
     * and dropping duplicates (an app already in the group is not added twice).
     */
    public static <T> List<T> mergeDistinct(List<T> existing, List<T> additions) {
        LinkedHashSet<T> merged = new LinkedHashSet<>(existing);
        merged.addAll(additions);
        return new ArrayList<>(merged);
    }
}
