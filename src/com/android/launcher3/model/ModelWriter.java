/*
 * Copyright (C) 2017 The Android Open Source Project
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

package com.android.launcher3.model;

import static com.android.launcher3.LauncherSettings.Favorites.TABLE_NAME;
import static com.android.launcher3.provider.LauncherDbUtils.itemIdMatch;
import static com.android.launcher3.util.Executors.MODEL_EXECUTOR;

import android.content.ContentValues;
import android.content.Context;
import android.text.TextUtils;
import android.util.Log;
import android.util.SparseIntArray;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.android.launcher3.LauncherModel;
import com.android.launcher3.LauncherPrefs;
import com.android.launcher3.LauncherModel.CallbackTask;
import com.android.launcher3.LauncherSettings.Favorites;
import com.android.launcher3.Utilities;
import com.android.launcher3.celllayout.CellPosMapper;
import com.android.launcher3.celllayout.CellPosMapper.CellPos;
import com.android.launcher3.config.FeatureFlags;
import com.android.launcher3.logging.FileLog;
import com.android.launcher3.model.BgDataModel.Callbacks;
import com.android.launcher3.model.data.CollectionInfo;
import com.android.launcher3.model.data.FolderInfo;
import com.android.launcher3.model.data.ItemInfo;
import com.android.launcher3.model.data.LauncherAppWidgetInfo;
import com.android.launcher3.model.data.WorkspaceItemInfo;
import com.android.launcher3.provider.LauncherDbUtils.SQLiteTransaction;
import com.android.launcher3.util.ContentWriter;
import com.android.launcher3.util.Executors;
import com.android.launcher3.util.IntArray;
import com.android.launcher3.util.ItemInfoMatcher;
import com.android.launcher3.util.LooperExecutor;
import com.android.launcher3.widget.LauncherWidgetHolder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

/**
 * Class for handling model updates.
 */
public class ModelWriter {

    private static final String TAG = "ModelWriter";

    private final Context mContext;
    private final LauncherModel mModel;
    private final BgDataModel mBgDataModel;
    private final LooperExecutor mUiExecutor;

    @Nullable
    private final Callbacks mOwner;

    private final boolean mVerifyChanges;

    // Keep track of delete operations that occur when an Undo option is present; we
    // may not commit.
    private final List<ModelTask> mDeleteRunnables = new ArrayList<>();
    private boolean mPreparingToUndo;
    private final CellPosMapper mCellPosMapper;

    public ModelWriter(Context context, LauncherModel model, BgDataModel dataModel,
            boolean verifyChanges, CellPosMapper cellPosMapper, @Nullable Callbacks owner) {
        mContext = context;
        mModel = model;
        mBgDataModel = dataModel;
        mVerifyChanges = verifyChanges;
        mOwner = owner;
        mCellPosMapper = cellPosMapper;
        mUiExecutor = Executors.MAIN_EXECUTOR;
    }

    /** Updates the location properties of the item */
    public void updateItemInfoProps(
            ItemInfo item, int container, int screenId, int cellX, int cellY) {
        CellPos modelPos = mCellPosMapper.mapPresenterToModel(cellX, cellY, screenId, container);
        item.container = container;
        item.cellX = modelPos.cellX;
        item.cellY = modelPos.cellY;
        item.screenId = modelPos.screenId;
    }

    /**
     * Adds an item to the DB if it was not created previously, or move it to a new
     * <container, screen, cellX, cellY>
     */
    public void addOrMoveItemInDatabase(ItemInfo item,
            int container, int screenId, int cellX, int cellY) {
        if (item.id == ItemInfo.NO_ID) {
            // From all apps
            addItemToDatabase(item, container, screenId, cellX, cellY);
        } else {
            // From somewhere else
            moveItemInDatabase(item, container, screenId, cellX, cellY);
        }
    }

    private void checkItemInfoLocked(int itemId, ItemInfo item, StackTraceElement[] stackTrace) {
        ItemInfo modelItem = mBgDataModel.itemsIdMap.get(itemId);
        if (modelItem != null && item != modelItem) {
            // check all the data is consistent
            if (!Utilities.IS_DEBUG_DEVICE && !FeatureFlags.IS_STUDIO_BUILD
                    && modelItem instanceof WorkspaceItemInfo
                    && item instanceof WorkspaceItemInfo) {
                if (modelItem.title.toString().equals(item.title.toString()) &&
                        modelItem.getIntent().filterEquals(item.getIntent()) &&
                        modelItem.id == item.id &&
                        modelItem.itemType == item.itemType &&
                        modelItem.container == item.container &&
                        modelItem.screenId == item.screenId &&
                        modelItem.cellX == item.cellX &&
                        modelItem.cellY == item.cellY &&
                        modelItem.spanX == item.spanX &&
                        modelItem.spanY == item.spanY) {
                    // For all intents and purposes, this is the same object
                    return;
                }
            }

            // the modelItem needs to match up perfectly with item if our model is
            // to be consistent with the database-- for now, just require
            // modelItem == item or the equality check above
            String msg = "item: " + ((item != null) ? item.toString() : "null") +
                    "modelItem: " +
                    ((modelItem != null) ? modelItem.toString() : "null") +
                    "Error: ItemInfo passed to checkItemInfo doesn't match original";
            RuntimeException e = new RuntimeException(msg);
            if (stackTrace != null) {
                e.setStackTrace(stackTrace);
            }
            throw e;
        }
    }
    
    /**
     * Clears all views from the home screen.
     */
    public boolean clearAllHomeScreenViewsByType(int type) {
        final ArrayList<ItemInfo> itemsToRemove = new ArrayList<>();
        synchronized (mBgDataModel) {
            for (ItemInfo item : mBgDataModel.itemsIdMap) {
                if (item.container == type) {
                    itemsToRemove.add(item);
                }
            }
        }

        if (itemsToRemove.isEmpty()) {
            return false;
        }

        deleteItemsFromDatabase(itemsToRemove, "clearAllHomeScreenViewsByType");
        return true;
    }

    /**
     * Move an item in the DB to a new <container, screen, cellX, cellY>
     */
    public void moveItemInDatabase(final ItemInfo item,
            int container, int screenId, int cellX, int cellY) {
        CellPos modelPos = mCellPosMapper.mapPresenterToModel(cellX, cellY, screenId, container);
        ContentValues values = new ContentValues();
        values.put(Favorites.CONTAINER, container);
        values.put(Favorites.CELLX, modelPos.cellX);
        values.put(Favorites.CELLY, modelPos.cellY);
        values.put(Favorites.RANK, item.rank);
        values.put(Favorites.SCREEN, modelPos.screenId);
        enqueueDeleteRunnable(new UpdateItemPositionRunnable(item, values));
    }

    /**
     * Move items in the DB to a new <container, screen, cellX, cellY>. We assume
     * that the
     * cellX, cellY have already been updated on the ItemInfos.
     */
    public void moveItemsInDatabase(final ArrayList<ItemInfo> items, int container, int screen) {
        ArrayList<ContentValues> contentValues = new ArrayList<>();
        int count = items.size();

        for (int i = 0; i < count; i++) {
            ItemInfo item = items.get(i);
            CellPos modelPos =
                    mCellPosMapper.mapPresenterToModel(item.cellX, item.cellY, screen, container);

            final ContentValues values = new ContentValues();
            values.put(Favorites.CONTAINER, container);
            values.put(Favorites.CELLX, modelPos.cellX);
            values.put(Favorites.CELLY, modelPos.cellY);
            values.put(Favorites.RANK, item.rank);
            values.put(Favorites.SCREEN, modelPos.screenId);

            contentValues.add(values);
        }
        enqueueDeleteRunnable(new UpdateItemsRunnable(items, contentValues));
    }

    /**
     * Remaps workspace screen ids for all desktop items using the provided mapping.
     */
    public void moveWorkspaceScreensInDatabase(SparseIntArray screenIdMap) {
        moveWorkspaceScreensInDatabase(screenIdMap, null);
    }

    /**
     * Remaps workspace screen ids for all desktop items using the provided mapping.
     *
     * @param onComplete optional runnable executed on the main thread after item callbacks are
     *                   dispatched (always runs, including when there are no item updates).
     */
    public void moveWorkspaceScreensInDatabase(SparseIntArray screenIdMap, Runnable onComplete) {
        if (screenIdMap == null || screenIdMap.size() == 0) {
            if (onComplete != null) {
                mUiExecutor.execute(onComplete);
            }
            return;
        }
        ModelVerifier verifier = new ModelVerifier();
        enqueueDeleteRunnable(newModelTask(() -> {
            try (SQLiteTransaction t = mModel.getModelDbController().newTransaction()) {
                // First pass to temporary ids to avoid collisions in cycles.
                for (int i = 0; i < screenIdMap.size(); i++) {
                    int fromScreenId = screenIdMap.keyAt(i);
                    int tempScreenId = Integer.MIN_VALUE + i;
                    ContentValues tempValues = new ContentValues();
                    tempValues.put(Favorites.SCREEN, tempScreenId);
                    mModel.getModelDbController().update(
                            tempValues,
                            Favorites.CONTAINER + "=" + Favorites.CONTAINER_DESKTOP + " AND "
                                    + Favorites.SCREEN + "=" + fromScreenId,
                            null);
                }
                // Second pass to final ids.
                for (int i = 0; i < screenIdMap.size(); i++) {
                    int toScreenId = screenIdMap.valueAt(i);
                    int tempScreenId = Integer.MIN_VALUE + i;
                    ContentValues finalValues = new ContentValues();
                    finalValues.put(Favorites.SCREEN, toScreenId);
                    mModel.getModelDbController().update(
                            finalValues,
                            Favorites.CONTAINER + "=" + Favorites.CONTAINER_DESKTOP + " AND "
                                    + Favorites.SCREEN + "=" + tempScreenId,
                            null);
                }
                t.commit();
            } catch (Exception e) {
                Log.e(TAG, "Failed to remap workspace screens", e);
                if (onComplete != null) {
                    mUiExecutor.execute(onComplete);
                }
                return;
            }

            ArrayList<ItemInfo> updatedItems = new ArrayList<>();
            synchronized (mBgDataModel) {
                for (ItemInfo item : mBgDataModel.itemsIdMap) {
                    if (item.container != Favorites.CONTAINER_DESKTOP) {
                        continue;
                    }
                    int newScreenId = screenIdMap.get(item.screenId, item.screenId);
                    if (newScreenId != item.screenId) {
                        item.screenId = newScreenId;
                        updatedItems.add(item);
                    }
                }
                if (!updatedItems.isEmpty()) {
                    mBgDataModel.updateItems(updatedItems, mOwner);
                }
                verifier.verifyModel();
            }
            final HashSet<ItemInfo> updates = new HashSet<>(updatedItems);
            mUiExecutor.execute(() -> {
                if (!updates.isEmpty()) {
                    if (mOwner != null) {
                        mOwner.bindItemsUpdated(updates);
                    }
                    notifyOtherCallbacks(c -> c.bindItemsUpdated(updates));
                }
                if (onComplete != null) {
                    onComplete.run();
                }
            });
        }));
    }

    /**
     * Persists explicit workspace screen order synchronously.
     */
    public void persistWorkspaceScreenOrderSync(IntArray screenOrder) {
        if (screenOrder == null || screenOrder.isEmpty()) {
            return;
        }
        String serialized = screenOrder.toConcatString();
        LauncherPrefs.get(mContext).putSync(LauncherPrefs.WORKSPACE_SCREEN_ORDER.to(serialized));
    }

    /**
     * Move and/or resize item in the DB to a new <container, screen, cellX, cellY,
     * spanX, spanY>
     */
    public void modifyItemInDatabase(final ItemInfo item,
            int container, int screenId, int cellX, int cellY, int spanX, int spanY) {
        CellPos modelPos = mCellPosMapper.mapPresenterToModel(cellX, cellY, screenId, container);
        ContentValues values = new ContentValues();
        values.put(Favorites.CONTAINER, container);
        values.put(Favorites.CELLX, modelPos.cellX);
        values.put(Favorites.CELLY, modelPos.cellY);
        values.put(Favorites.RANK, item.rank);
        values.put(Favorites.SPANX, spanX);
        values.put(Favorites.SPANY, spanY);
        values.put(Favorites.SCREEN, modelPos.screenId);
        new UpdateItemPositionRunnable(item, values).executeOnModelThread();
    }

    /**
     * Update an item to the database in a specified container.
     */
    public void updateItemInDatabase(ItemInfo item) {
        notifyItemModified(item);
        new UpdateItemRunnable(item, () -> {
            ContentWriter writer = new ContentWriter(mContext);
            item.onAddToDatabase(writer);
            return writer;
        }).executeOnModelThread();
    }

    public void notifyItemModified(ItemInfo item) {
        notifyOtherCallbacks(c -> c.bindItemsUpdated(Collections.singleton(item)));
    }

    /**
     * Add an item to the database in a specified container. Sets the container,
     * screen, cellX and
     * cellY fields of the item. Also assigns an ID to the item.
     */
    public void addItemToDatabase(final ItemInfo item,
            int container, int screenId, int cellX, int cellY) {
        updateItemInfoProps(item, container, screenId, cellX, cellY);
        addItemsToDatabase(Collections.singletonList(item));
    }

    /**
     * Add provided items to the database. Also assigns an ID to each item.
     */
    public void addItemsToDatabase(final List<ItemInfo> items) {
        items.forEach(info -> info.id = mModel.getModelDbController().generateNewItemId());

        ModelVerifier verifier = new ModelVerifier();
        final StackTraceElement[] stackTrace = new Throwable().getStackTrace();
        newModelTask(() -> {
            // Persist the complete batch atomically. The in-memory model and callbacks are only
            // updated after the database transaction has committed successfully.
            try (SQLiteTransaction transaction =
                    mModel.getModelDbController().newTransaction()) {
                for (ItemInfo item : items) {
                    final ContentWriter writer = new ContentWriter(mContext);
                    item.onAddToDatabase(writer);
                    writer.put(Favorites._ID, item.id);
                    int insertedRowId = insertItem(writer.getValues(mContext));
                    if (insertedRowId != item.id) {
                        throw new IllegalStateException(
                                "Failed to insert workspace item " + item.id
                                        + "; database returned row id " + insertedRowId);
                    }
                }
                transaction.commit();
            } catch (Exception e) {
                // Do not leave caller-owned items with IDs for rows that were rolled back.
                items.forEach(item -> item.id = ItemInfo.NO_ID);
                Log.e(TAG, "Failed to add workspace items; batch was rolled back", e);
                return;
            }

            synchronized (mBgDataModel) {
                for (ItemInfo item : items) {
                    checkItemInfoLocked(item.id, item, stackTrace);
                }
                mBgDataModel.addItems(mContext, items, mOwner);
                verifier.verifyModel();
            }
            notifyOtherCallbacks(c -> c.bindItemsAdded(items));
        }).executeOnModelThread();
    }

    /**
     * Inserts a workspace item. Kept protected so tests can simulate database insert failures.
     */
    protected int insertItem(ContentValues values) {
        return mModel.getModelDbController().insert(values);
    }

    /**
     * Removes the specified item from the database
     */
    public void deleteItemFromDatabase(ItemInfo item, @Nullable final String reason) {
        deleteItemsFromDatabase(Arrays.asList(item), reason);
    }

    /**
     * Removes all the items from the database matching {@param matcher}.
     */
    public void deleteItemsFromDatabase(@NonNull final Predicate<ItemInfo> matcher,
            @Nullable final String reason) {
        deleteItemsFromDatabase(StreamSupport.stream(mBgDataModel.itemsIdMap.spliterator(), false)
                .filter(matcher).collect(Collectors.toList()), reason);
    }

    /**
     * Removes the specified items from the database
     */
    public void deleteItemsFromDatabase(final Collection<? extends ItemInfo> items,
            @Nullable final String reason) {
        ModelVerifier verifier = new ModelVerifier();
        FileLog.d(TAG, "removing items from db " + items.stream().map(
                (item) -> item.getTargetComponent() == null ? ""
                        : item.getTargetComponent().getPackageName())
                .collect(
                        Collectors.joining(","))
                + ". Reason: [" + (TextUtils.isEmpty(reason) ? "unknown" : reason) + "]");
        notifyDelete(items);
        enqueueDeleteRunnable(newModelTask(() -> {
            try (SQLiteTransaction transaction =
                    mModel.getModelDbController().newTransaction()) {
                for (ItemInfo item : items) {
                    int deletedRows = deleteItem(item.id);
                    if (deletedRows != 1) {
                        throw new IllegalStateException(
                                "Expected to delete one workspace item with id " + item.id
                                        + " but deleted " + deletedRows);
                    }
                }
                transaction.commit();
            } catch (Exception e) {
                Log.e(TAG, "Failed to delete workspace items; reloading model", e);
                mModel.forceReload();
                return;
            }

            // Keep the in-memory model unchanged until every database deletion commits.
            mBgDataModel.removeItem(mContext, items, mOwner);
            verifier.verifyModel();
        }));
    }

    /**
     * Deletes one workspace item. Kept protected so tests can simulate delete failures.
     */
    protected int deleteItem(int itemId) {
        return mModel.getModelDbController().delete(itemIdMatch(itemId), null);
    }

    /**
     * Solina: returns the in-memory item with the given id, or null if there is none.
     * Used to find the parent folder of a nested folder or of an item inside one.
     */
    @Nullable
    public ItemInfo getItemById(int itemId) {
        return mBgDataModel.itemsIdMap.get(itemId);
    }

    /**
     * Remove the specified folder and all its contents from the database.
     */
    public void deleteCollectionAndContentsFromDatabase(final CollectionInfo info) {
        ModelVerifier verifier = new ModelVerifier();
        notifyDelete(Collections.singleton(info));

        enqueueDeleteRunnable(newModelTask(() -> {
            try (SQLiteTransaction transaction =
                    mModel.getModelDbController().newTransaction()) {
                // Solina: a nested folder's own children live under the nested folder's
                // id, not under this folder's id — delete them too, or they would be
                // orphaned in the database.
                for (ItemInfo child : info.getContents()) {
                    if (child instanceof FolderInfo nested) {
                        deleteCollectionContents(nested.id);
                    }
                }
                deleteCollectionContents(info.id);
                int deletedCollectionRows = deleteCollectionRecord(info.id);
                if (deletedCollectionRows != 1) {
                    throw new IllegalStateException(
                            "Expected to delete one collection with id " + info.id
                                    + " but deleted " + deletedCollectionRows);
                }
                transaction.commit();
            } catch (Exception e) {
                Log.e(TAG, "Failed to delete collection and its contents; reloading model", e);
                mModel.forceReload();
                return;
            }

            List<ItemInfo> itemsToDelete = new ArrayList<>(info.getContents());
            // Solina: include the nested folders' children in the in-memory removal.
            for (ItemInfo child : info.getContents()) {
                if (child instanceof FolderInfo nested) {
                    itemsToDelete.addAll(nested.getContents());
                }
            }
            itemsToDelete.add(info);
            mBgDataModel.removeItem(mContext, itemsToDelete, mOwner);
            verifier.verifyModel();
        }));
    }

    /**
     * Deletes all direct children of a collection. Kept protected for rollback tests.
     */
    protected int deleteCollectionContents(int collectionId) {
        return mModel.getModelDbController().delete(
                Favorites.CONTAINER + "=" + collectionId, null);
    }

    /**
     * Deletes a collection record. Kept protected for rollback tests.
     */
    protected int deleteCollectionRecord(int collectionId) {
        return mModel.getModelDbController().delete(
                Favorites._ID + "=" + collectionId, null);
    }

    /**
     * Deletes the widget info and the widget id.
     */
    public void deleteWidgetInfo(final LauncherAppWidgetInfo info, LauncherWidgetHolder holder,
            @Nullable final String reason) {
        notifyDelete(Collections.singleton(info));
        if (holder != null && !info.isCustomWidget() && info.isWidgetIdAllocated()) {
            // Deleting an app widget ID is a void call but writes to disk before returning
            // to the caller...
            enqueueDeleteRunnable(newModelTask(() -> holder.deleteAppWidgetId(info.appWidgetId)));
        }
        deleteItemFromDatabase(info, reason);
    }

    private void notifyDelete(Collection<? extends ItemInfo> items) {
        notifyOtherCallbacks(c -> c.bindWorkspaceComponentsRemoved(ItemInfoMatcher.ofItems(items)));
    }

    /**
     * Delete operations tracked using {@link #enqueueDeleteRunnable} will only be
     * called
     * if {@link #commitDelete} is called. Note that one of {@link #commitDelete()}
     * or
     * {@link #abortDelete} MUST be called after this method, or else all delete
     * operations will remain uncommitted indefinitely.
     */
    public void prepareToUndoDelete() {
        if (!mPreparingToUndo) {
            if (!mDeleteRunnables.isEmpty() && FeatureFlags.IS_STUDIO_BUILD) {
                throw new IllegalStateException("There are still uncommitted delete operations!");
            }
            mDeleteRunnables.clear();
            mPreparingToUndo = true;
        }
    }

    /**
     * If {@link #prepareToUndoDelete} has been called, we store the Runnable to be
     * run when
     * {@link #commitDelete()} is called (or abandoned if {@link #abortDelete} is
     * called).
     * Otherwise, we run the Runnable immediately.
     */
    private void enqueueDeleteRunnable(ModelTask r) {
        if (mPreparingToUndo) {
            mDeleteRunnables.add(r);
        } else {
            r.executeOnModelThread();
        }
    }

    public void commitDelete() {
        mPreparingToUndo = false;
        mDeleteRunnables.forEach(ModelTask::executeOnModelThread);
        mDeleteRunnables.clear();
    }

    /**
     * Aborts a previous delete operation pending commit
     */
    public void abortDelete() {
        mPreparingToUndo = false;
        mDeleteRunnables.clear();
        // We do a full reload here instead of just a rebind because Folders change
        // their internal
        // state when dragging an item out, which clobbers the rebind unless we load
        // from the DB.
        mModel.forceReload();
    }

    private void notifyOtherCallbacks(CallbackTask task) {
        if (mOwner == null) {
            // If the call is happening from a model, it will take care of updating the
            // callbacks
            return;
        }
        mUiExecutor.execute(() -> {
            for (Callbacks c : mModel.getCallbacks()) {
                if (c != mOwner) {
                    task.execute(c);
                }
            }
        });
    }

    private class UpdateItemRunnable extends UpdateItemBaseRunnable {
        private final ItemInfo mItem;
        private final Supplier<ContentWriter> mWriter;
        private final int mItemId;

        UpdateItemRunnable(ItemInfo item, Supplier<ContentWriter> writer) {
            mItem = item;
            mWriter = writer;
            mItemId = item.id;
        }

        @Override
        public void runImpl() {
            int updatedRows = mModel.getModelDbController().update(
                    mWriter.get().getValues(mContext), itemIdMatch(mItemId), null);
            if (updatedRows != 1) {
                Log.e(TAG, "Expected to update one workspace item with id " + mItemId
                        + " but updated " + updatedRows + "; reloading model");
                mModel.forceReload();
                return;
            }
            updateItemArrays(mItem, mItemId);
            mBgDataModel.updateItems(Collections.singletonList(mItem), mOwner);
        }
    }

    /**
     * Persists a new item position before mutating the in-memory ItemInfo.
     */
    private class UpdateItemPositionRunnable extends UpdateItemBaseRunnable {
        private final ItemInfo mItem;
        private final ContentValues mValues;

        UpdateItemPositionRunnable(ItemInfo item, ContentValues values) {
            mItem = item;
            mValues = values;
        }

        @Override
        public void runImpl() {
            int updatedRows = mModel.getModelDbController().update(
                    mValues, itemIdMatch(mItem.id), null);
            if (updatedRows != 1) {
                Log.e(TAG, "Expected to update one workspace item with id " + mItem.id
                        + " but updated " + updatedRows + "; reloading model");
                // The caller may have already changed this mutable ItemInfo instance.
                mModel.forceReload();
                return;
            }

            mItem.container = mValues.getAsInteger(Favorites.CONTAINER);
            mItem.cellX = mValues.getAsInteger(Favorites.CELLX);
            mItem.cellY = mValues.getAsInteger(Favorites.CELLY);
            mItem.rank = mValues.getAsInteger(Favorites.RANK);
            mItem.screenId = mValues.getAsInteger(Favorites.SCREEN);
            if (mValues.containsKey(Favorites.SPANX)) {
                mItem.spanX = mValues.getAsInteger(Favorites.SPANX);
                mItem.spanY = mValues.getAsInteger(Favorites.SPANY);
            }

            updateItemArrays(mItem, mItem.id);
            synchronized (mBgDataModel) {
                mBgDataModel.updateItems(Collections.singletonList(mItem), mOwner);
            }
            notifyOtherCallbacks(c -> c.bindItemsUpdated(Collections.singleton(mItem)));
        }
    }

    private class UpdateItemsRunnable extends UpdateItemBaseRunnable {
        private final ArrayList<ContentValues> mValues;
        private final ArrayList<ItemInfo> mItems;

        UpdateItemsRunnable(ArrayList<ItemInfo> items, ArrayList<ContentValues> values) {
            mValues = values;
            mItems = items;
        }

        @Override
        public void runImpl() {
            try (SQLiteTransaction t = mModel.getModelDbController().newTransaction()) {
                int count = mItems.size();
                for (int i = 0; i < count; i++) {
                    ItemInfo item = mItems.get(i);
                    int updatedRows = mModel.getModelDbController().update(
                            mValues.get(i), itemIdMatch(item.id), null);
                    if (updatedRows != 1) {
                        throw new IllegalStateException(
                                "Expected to update one workspace item with id " + item.id
                                        + " but updated " + updatedRows);
                    }
                }
                t.commit();
            } catch (Exception e) {
                Log.e(TAG, "Failed to update workspace items; reloading model from database", e);
                // Callers may have already changed the mutable ItemInfo instances before queuing
                // this operation. Reload to restore the last committed database state.
                mModel.forceReload();
                return;
            }

            // Apply the new positions only after the database transaction has committed.
            for (int i = 0; i < mItems.size(); i++) {
                ItemInfo item = mItems.get(i);
                ContentValues values = mValues.get(i);
                item.container = values.getAsInteger(Favorites.CONTAINER);
                item.cellX = values.getAsInteger(Favorites.CELLX);
                item.cellY = values.getAsInteger(Favorites.CELLY);
                item.rank = values.getAsInteger(Favorites.RANK);
                item.screenId = values.getAsInteger(Favorites.SCREEN);
                updateItemArrays(item, item.id);
            }
            synchronized (mBgDataModel) {
                mBgDataModel.updateItems(mItems, mOwner);
            }
            notifyOtherCallbacks(c -> c.bindItemsUpdated(new HashSet<>(mItems)));
        }
    }

    private abstract class UpdateItemBaseRunnable extends ModelTask {
        private final StackTraceElement[] mStackTrace;
        private final ModelVerifier mVerifier = new ModelVerifier();

        UpdateItemBaseRunnable() {
            super(true);
            mStackTrace = new Throwable().getStackTrace();
        }

        protected void updateItemArrays(ItemInfo item, int itemId) {
            // Lock on mBgLock *after* the db operation
            synchronized (mBgDataModel) {
                checkItemInfoLocked(itemId, item, mStackTrace);

                if (item.container != Favorites.CONTAINER_DESKTOP &&
                        item.container != Favorites.CONTAINER_HOTSEAT) {
                    // Item is in a collection, make sure this collection exists
                    if (!(mBgDataModel.itemsIdMap.get(item.container) instanceof CollectionInfo)) {
                        // An items container is being set to a that of an item which is not in
                        // the list of collections.
                        String msg = "item: " + item + " container being set to: " +
                                item.container + ", not in the list of collections";
                        Log.e(TAG, msg);
                    }
                }
                mVerifier.verifyModel();
            }
        }
    }

    private abstract class ModelTask implements Runnable {

        private final int mLoadId = mBgDataModel.lastLoadId;
        private final boolean mReloadOnStale;

        ModelTask() {
            this(false);
        }

        ModelTask(boolean reloadOnStale) {
            mReloadOnStale = reloadOnStale;
        }

        @Override
        public final void run() {
            if (mLoadId != mModel.getLastLoadId()) {
                Log.d(TAG, "Model changed before the task could execute");
                if (mReloadOnStale) {
                    // Some update callers mutate ItemInfo before this task is queued.
                    // Restore the in-memory model from the committed database state.
                    mModel.forceReload();
                }
                return;
            }
            runImpl();
        }

        public final void executeOnModelThread() {
            MODEL_EXECUTOR.execute(this);
        }

        public abstract void runImpl();
    }

    private ModelTask newModelTask(Runnable r) {
        return new ModelTask() {
            @Override
            public void runImpl() {
                r.run();
            }
        };
    }

    /**
     * Utility class to verify model updates are propagated properly to the
     * callback.
     */
    public class ModelVerifier {

        final int startId;

        ModelVerifier() {
            startId = mBgDataModel.lastBindId;
        }

        void verifyModel() {
            if (!mVerifyChanges || !mModel.hasCallbacks()) {
                return;
            }

            int executeId = mBgDataModel.lastBindId;

            mUiExecutor.post(() -> {
                int currentId = mBgDataModel.lastBindId;
                if (currentId > executeId) {
                    // Model was already bound after job was executed.
                    return;
                }
                if (executeId == startId) {
                    // Bound model has not changed during the job
                    return;
                }

                // Bound model was changed between submitting the job and executing the job
                mModel.rebindCallbacks();
            });
        }
    }
}
