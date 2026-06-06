package dev.bentianjia.globalreplay.recording;

import org.bukkit.inventory.ItemStack;
import org.bukkit.util.io.BukkitObjectInputStream;
import org.bukkit.util.io.BukkitObjectOutputStream;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;

public final class ItemSnapshotCodec {
    private ItemSnapshotCodec() {
    }

    public static String encode(ItemStack[] items) throws IOException {
        try (ByteArrayOutputStream byteOutput = new ByteArrayOutputStream();
             BukkitObjectOutputStream output = new BukkitObjectOutputStream(byteOutput)) {
            output.writeInt(items.length);
            for (ItemStack item : items) {
                output.writeObject(item);
            }
            output.flush();
            return Base64.getEncoder().encodeToString(byteOutput.toByteArray());
        }
    }

    public static ItemStack[] decode(String snapshot) throws IOException, ClassNotFoundException {
        byte[] raw = Base64.getDecoder().decode(snapshot);
        try (BukkitObjectInputStream input = new BukkitObjectInputStream(new ByteArrayInputStream(raw))) {
            int length = input.readInt();
            ItemStack[] items = new ItemStack[length];
            for (int index = 0; index < length; index++) {
                items[index] = (ItemStack) input.readObject();
            }
            return items;
        }
    }
}
