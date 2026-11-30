package com.expiryguard.app;

import android.content.ContentValues;
import android.content.Context;
import android.database.sqlite.SQLiteConstraintException;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class DatabaseHelper extends SQLiteOpenHelper {
    private static final String DB_NAME = "expiryguard.db";
    private static final int DB_VERSION = 3;
    private static final String TABLE = "products";
    private static final String USERS = "users";

    private final Context appContext;

    public DatabaseHelper(Context context) {
        super(context.getApplicationContext(), DB_NAME, null, DB_VERSION);
        this.appContext = context.getApplicationContext();
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "name TEXT NOT NULL, "
                + "category TEXT NOT NULL, "
                + "expiry_date TEXT NOT NULL, "
                + "photo_path TEXT, "
                + "user_id INTEGER NOT NULL DEFAULT 0)");
        createUsersTable(db);
        seedIfEmpty(db);
    }

    private void createUsersTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS " + USERS + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "name TEXT NOT NULL, "
                + "email TEXT NOT NULL UNIQUE COLLATE NOCASE, "
                + "password_hash TEXT NOT NULL)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            db.execSQL("UPDATE " + TABLE + " SET category = 'Food & beverages' WHERE category = 'Food'");
            db.execSQL("UPDATE " + TABLE + " SET category = 'Medications' WHERE category = 'Medication'");
        }
        if (oldVersion < 3) {
            // Existing products get user_id = 0; the first account created adopts them.
            db.execSQL("ALTER TABLE " + TABLE + " ADD COLUMN user_id INTEGER NOT NULL DEFAULT 0");
            createUsersTable(db);
        }
        seedIfEmpty(db);
    }

    private void seedIfEmpty(SQLiteDatabase db) {
        try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM " + TABLE, null)) {
            if (c.moveToFirst() && c.getInt(0) > 0) return;
        }
        String[][] samples = {
                {"Fresh milk", ExpiryUtils.FOOD, "3"},
                {"Greek yogurt", ExpiryUtils.FOOD, "5"},
                {"Orange juice", ExpiryUtils.FOOD, "21"},
                {"Paracetamol", ExpiryUtils.MEDICATION, "120"},
                {"Vitamin C", ExpiryUtils.MEDICATION, "-10"},
                {"Face moisturizer", ExpiryUtils.SKIN_CARE, "60"},
                {"Mascara", ExpiryUtils.COSMETICS, "-30"},
        };
        LocalDate today = LocalDate.now();
        for (String[] s : samples) {
            ContentValues v = new ContentValues();
            v.put("name", s[0]);
            v.put("category", s[1]);
            v.put("expiry_date", ExpiryUtils.store(today.plusDays(Long.parseLong(s[2]))));
            db.insert(TABLE, null, v);
        }
    }

    private ContentValues values(Product p) {
        ContentValues v = new ContentValues();
        v.put("name", p.name);
        v.put("category", p.category);
        v.put("expiry_date", p.expiryDate);
        v.put("photo_path", p.photoPath);
        return v; // user_id is added only when inserting (see addProduct)
    }

    public long addProduct(Product p) {
        ContentValues v = values(p);
        v.put("user_id", Prefs.getUserId(appContext));
        return getWritableDatabase().insert(TABLE, null, v);
    }

    public int updateProduct(Product p) {
        return getWritableDatabase().update(TABLE, values(p), "id = ?",
                new String[]{String.valueOf(p.id)});
    }

    public int deleteProduct(long id) {
        return getWritableDatabase().delete(TABLE, "id = ?", new String[]{String.valueOf(id)});
    }

    public Product getProduct(long id) {
        try (Cursor c = getReadableDatabase().query(TABLE, null, "id = ?",
                new String[]{String.valueOf(id)}, null, null, null)) {
            return c.moveToFirst() ? fromCursor(c) : null;
        }
    }

    public List<Product> getAllProducts() {
        List<Product> list = new ArrayList<>();
        try (Cursor c = getReadableDatabase().query(TABLE, null, "user_id = ?",
                new String[]{String.valueOf(Prefs.getUserId(appContext))}, null, null, "id ASC")) {
            while (c.moveToNext()) list.add(fromCursor(c));
        }
        return list;
    }

    // ---------- Accounts ----------

    /** Creates an account. Returns the new id, or -1 if the email is already used. */
    public long addUser(String name, String email, String password) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put("name", name);
        v.put("email", email);
        v.put("password_hash", PasswordUtils.hash(password));
        db.beginTransaction();
        try {
            long id = db.insertOrThrow(USERS, null, v);
            // The sample / pre-login products (user_id = 0) go to the first account.
            db.execSQL("UPDATE " + TABLE + " SET user_id = ? WHERE user_id = 0", new Object[]{id});
            db.setTransactionSuccessful();
            return id;
        } catch (SQLiteConstraintException e) {
            return -1;
        } finally {
            db.endTransaction();
        }
    }

    /** Returns the account if the email and password match, otherwise null. */
    public User login(String email, String password) {
        try (Cursor c = getReadableDatabase().query(USERS, null, "email = ?",
                new String[]{email}, null, null, null)) {
            if (!c.moveToFirst()) return null;
            User u = userFromCursor(c);
            return PasswordUtils.verify(password, u.passwordHash) ? u : null;
        }
    }

    public User getUser(long id) {
        try (Cursor c = getReadableDatabase().query(USERS, null, "id = ?",
                new String[]{String.valueOf(id)}, null, null, null)) {
            return c.moveToFirst() ? userFromCursor(c) : null;
        }
    }

    private User userFromCursor(Cursor c) {
        return new User(
                c.getLong(c.getColumnIndexOrThrow("id")),
                c.getString(c.getColumnIndexOrThrow("name")),
                c.getString(c.getColumnIndexOrThrow("email")),
                c.getString(c.getColumnIndexOrThrow("password_hash")));
    }

    private Product fromCursor(Cursor c) {
        return new Product(
                c.getLong(c.getColumnIndexOrThrow("id")),
                c.getString(c.getColumnIndexOrThrow("name")),
                c.getString(c.getColumnIndexOrThrow("category")),
                c.getString(c.getColumnIndexOrThrow("expiry_date")),
                c.getString(c.getColumnIndexOrThrow("photo_path")));
    }
}
