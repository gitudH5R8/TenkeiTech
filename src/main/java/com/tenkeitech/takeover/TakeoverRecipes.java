/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.takeover;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTBase.NBTPrimitive;
import net.minecraft.nbt.NBTTagByteArray;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagIntArray;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraftforge.fluids.FluidStack;

import com.tenkeitech.TenkeiTech;

import gregtech.api.recipe.RecipeMetadataKey;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility;

/** Fingerprints use registry names and complete supported recipe data, never NEI/list indices. */
public final class TakeoverRecipes {

    public static final int HASH_VERSION = 2;
    public static final TakeoverAdapter ASSEMBLER = TakeoverAdapters.ASSEMBLER;
    private static final Map<String, GTRecipe> RECIPES = new HashMap<>();
    private static final Map<GTRecipe, NBTTagCompound> KEYS = new IdentityHashMap<>();
    private static final Map<OutputKey, List<GTRecipe>> OUTPUTS = new HashMap<>();
    private static boolean built;

    private TakeoverRecipes() {}

    public static synchronized void invalidate() {
        built = false;
        RECIPES.clear();
        KEYS.clear();
        OUTPUTS.clear();
    }

    public static synchronized NBTTagCompound key(GTRecipe recipe) {
        build();
        NBTTagCompound tag = KEYS.get(recipe);
        return tag == null ? null : (NBTTagCompound) tag.copy();
    }

    public static synchronized GTRecipe find(String hash) {
        build();
        return RECIPES.get(hash);
    }

    public static synchronized List<GTRecipe> producing(OutputKey output) {
        build();
        return OUTPUTS.getOrDefault(output, Collections.emptyList());
    }

    public static synchronized GTRecipe find(NBTTagCompound key) {
        GTRecipe r = find(hash(key));
        TakeoverAdapter adapter = TakeoverAdapters.byId(key.getString("adapter"));
        if (r == null || adapter == null || !adapter.supports(r) || !key.equals(KEYS.get(r))) return null;
        try {
            return key.equals(encode(adapter, r)) ? r : null;
        } catch (IllegalArgumentException unsupportedMetadata) {
            return null;
        }
    }

    private static void build() {
        if (built) return;
        long started = System.nanoTime();
        int scanned = 0;
        TenkeiTech.LOG.info("[GTTakeoverPlan] event=recipe-index-build-begin");
        built = true;
        for (TakeoverAdapter adapter : TakeoverAdapters.all()) for (GTRecipe r : adapter.map()
            .getAllRecipes()) {
                scanned++;
                if (!adapter.supports(r)) continue;
                NBTTagCompound key;
                try {
                    key = encode(adapter, r);
                } catch (IllegalArgumentException unsupportedMetadata) {
                    continue;
                }
                String hash = hash(key);
                // Ambiguous definitions are not safe durable recipe identities.
                if (RECIPES.containsKey(hash)) RECIPES.put(hash, null);
                else RECIPES.put(hash, r);
                KEYS.put(r, key);
            }
        for (Map.Entry<GTRecipe, NBTTagCompound> entry : KEYS.entrySet()) {
            GTRecipe recipe = entry.getKey();
            if (RECIPES.get(hash(entry.getValue())) != recipe) continue;
            OUTPUTS.computeIfAbsent(new OutputKey(recipe.mOutputs[0]), ignored -> new ArrayList<>())
                .add(recipe);
        }
        for (Map.Entry<OutputKey, List<GTRecipe>> entry : OUTPUTS.entrySet()) {
            entry.getValue()
                .sort(java.util.Comparator.comparing(recipe -> hash(KEYS.get(recipe))));
            entry.setValue(Collections.unmodifiableList(entry.getValue()));
        }
        TenkeiTech.LOG.info(
            "[GTTakeoverPlan] event=recipe-index-build-end elapsedMs={} scanned={} supported={}",
            TakeoverPlanTrace.millis(System.nanoTime() - started),
            scanned,
            KEYS.size());
    }

    private static NBTTagCompound encode(TakeoverAdapter adapter, GTRecipe r) {
        NBTTagCompound n = new NBTTagCompound();
        n.setString("adapter", adapter.id());
        n.setString("map", adapter.map().unlocalizedName);
        n.setString("category", r.getRecipeCategory().unlocalizedName);
        n.setTag("inputs", items(r.mInputs));
        n.setTag("outputs", items(r.mOutputs));
        n.setTag("fluids", fluids(r.mFluidInputs));
        n.setTag("fluidOutputs", fluids(r.mFluidOutputs));
        if (r.mInputChances != null) n.setIntArray("inputChances", r.mInputChances);
        if (r.mOutputChances != null) n.setIntArray("outputChances", r.mOutputChances);
        if (r.mFluidInputChances != null) n.setIntArray("fluidChances", r.mFluidInputChances);
        if (r.mFluidOutputChances != null) n.setIntArray("fluidOutputChances", r.mFluidOutputChances);
        n.setInteger("duration", r.mDuration);
        n.setInteger("eut", r.mEUt);
        n.setInteger("special", r.mSpecialValue);
        n.setBoolean("nbtSensitive", r.isNBTSensitive);
        n.setBoolean("emptyOutput", r.mNeedsEmptyOutput);
        n.setBoolean("buffered", r.mCanBeBuffered);
        n.setBoolean("hidden", r.mHidden);
        NBTTagCompound metadata = new NBTTagCompound();
        if (r.getMetadataStorage() != null) for (Map.Entry<RecipeMetadataKey<?>, Object> e : r.getMetadataStorage()
            .getEntries()) {
                Object value = e.getValue();
                if (value instanceof NBTBase b) metadata.setTag(
                    e.getKey()
                        .toString(),
                    b.copy());
                else if (value == null || value instanceof Number
                    || value instanceof Boolean
                    || value instanceof String
                    || value instanceof Enum<?>)
                    metadata.setString(
                        e.getKey()
                            .toString(),
                        value == null ? "null"
                            : value.getClass()
                                .getName() + ":"
                                + value);
                else throw new IllegalArgumentException("Unsupported assembler metadata");
            }
        n.setTag("metadata", metadata);
        return n;
    }

    private static NBTTagList items(ItemStack[] stacks) {
        NBTTagList list = new NBTTagList();
        for (ItemStack s : stacks) {
            NBTTagCompound n = s == null ? new NBTTagCompound() : GTUtility.saveItem(s);
            if (s != null) n.setString("id", net.minecraft.item.Item.itemRegistry.getNameForObject(s.getItem()));
            list.appendTag(n);
        }
        return list;
    }

    private static NBTTagList fluids(FluidStack[] stacks) {
        NBTTagList list = new NBTTagList();
        for (FluidStack s : stacks)
            list.appendTag(s == null ? new NBTTagCompound() : s.writeToNBT(new NBTTagCompound()));
        return list;
    }

    public static String hash(NBTTagCompound tag) {
        try {
            ByteArrayOutputStream encoded = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(encoded);
            writeCanonical(tag, out);
            byte[] bytes = MessageDigest.getInstance("SHA-256")
                .digest(encoded.toByteArray());
            StringBuilder result = new StringBuilder(64);
            String hex = "0123456789abcdef";
            for (byte b : bytes) result.append(hex.charAt((b & 255) >>> 4))
                .append(hex.charAt(b & 15));
            return result.toString();
        } catch (IOException | java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Typed values and lengths make the encoding unambiguous; NBT toString is not a serialization API. */
    private static void writeCanonical(NBTBase tag, DataOutputStream out) throws IOException {
        out.writeByte(tag.getId());
        switch (tag.getId()) {
            case 0 -> {}
            case 1 -> out.writeByte(((NBTPrimitive) tag).func_150290_f());
            case 2 -> out.writeShort(((NBTPrimitive) tag).func_150289_e());
            case 3 -> out.writeInt(((NBTPrimitive) tag).func_150287_d());
            case 4 -> out.writeLong(((NBTPrimitive) tag).func_150291_c());
            case 5 -> out.writeFloat(((NBTPrimitive) tag).func_150288_h());
            case 6 -> out.writeDouble(((NBTPrimitive) tag).func_150286_g());
            case 7 -> {
                byte[] values = ((NBTTagByteArray) tag).func_150292_c();
                out.writeInt(values.length);
                out.write(values);
            }
            case 8 -> writeString(((NBTTagString) tag).func_150285_a_(), out);
            case 9 -> {
                NBTTagList list = (NBTTagList) tag;
                out.writeByte(list.func_150303_d());
                out.writeInt(list.tagCount());
                // 1.7.10 has no public generic list getter. Removing from the copy's tail stays linear.
                NBTTagList remaining = (NBTTagList) list.copy();
                NBTBase[] entries = new NBTBase[list.tagCount()];
                for (int i = entries.length - 1; i >= 0; i--) entries[i] = remaining.removeTag(i);
                for (NBTBase entry : entries) writeCanonical(entry, out);
            }
            case 10 -> {
                NBTTagCompound compound = (NBTTagCompound) tag;
                List<String> keys = new ArrayList<>();
                for (Object key : compound.func_150296_c()) keys.add((String) key);
                Collections.sort(keys);
                out.writeInt(keys.size());
                for (String key : keys) {
                    writeString(key, out);
                    writeCanonical(compound.getTag(key), out);
                }
            }
            case 11 -> {
                int[] values = ((NBTTagIntArray) tag).func_150302_c();
                out.writeInt(values.length);
                for (int value : values) out.writeInt(value);
            }
            default -> throw new IllegalArgumentException("Unsupported NBT tag: " + tag.getId());
        }
    }

    private static void writeString(String value, DataOutputStream out) throws IOException {
        out.writeInt(value.length());
        // Preserve all UTF-16 code units, including values UTF-8 would replace with the same fallback byte.
        for (int i = 0; i < value.length(); i++) out.writeChar(value.charAt(i));
    }
}
