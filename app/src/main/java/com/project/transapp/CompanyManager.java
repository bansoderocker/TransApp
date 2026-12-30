package com.project.transapp;

import android.content.Context;
import android.content.SharedPreferences;
import android.app.Activity;
import android.graphics.Color;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.project.transapp.Model.Company;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class CompanyManager {

    private static final String PREF_NAME = "vTransCompanyPrefs";
    private static final String KEY_ACTIVE_COMPANY_ID = "active_company_id";
    private static final String KEY_ACTIVE_COMPANY_NAME = "active_company_name";
    private static final String KEY_ACTIVE_COMPANY_ROLE = "role";
    private static final String KEY_ACTIVE_OWNER_UID = "active_owner_uid";
    private static final String KEY_ACTIVE_USER_UID = "active_user_uid";

    private static CompanyManager instance;

    private String activeCompanyId = null;
    private String activeCompanyName = null;
    private String activeCompanyRole = null;
    private String activeOwnerUid = null;

    private final List<ActiveListener> activeListeners = new ArrayList<>();

    public interface CompanyFetchCallback {
        void onResult(List<Company> companies);
        void onError(String error);
    }

    private static class ActiveListener {
        final DatabaseReference reference;
        final ValueEventListener listener;

        ActiveListener(DatabaseReference reference, ValueEventListener listener) {
            this.reference = reference;
            this.listener = listener;
        }
    }

    private CompanyManager() {
    }

    public static synchronized CompanyManager getInstance() {
        if (instance == null) {
            instance = new CompanyManager();
        }
        return instance;
    }

    public void init(Context context) {
        if (context == null) return;
        SharedPreferences prefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String savedUserUid = prefs.getString(KEY_ACTIVE_USER_UID, null);
        if (user == null || savedUserUid == null || !savedUserUid.equals(user.getUid())) {
            prefs.edit().clear().apply();
            this.activeCompanyId = null;
            this.activeCompanyName = null;
            this.activeCompanyRole = null;
            this.activeOwnerUid = null;
            return;
        }
        this.activeCompanyId = prefs.getString(KEY_ACTIVE_COMPANY_ID, null);
        this.activeCompanyName = prefs.getString(KEY_ACTIVE_COMPANY_NAME, null);
        this.activeCompanyRole = prefs.getString(KEY_ACTIVE_COMPANY_ROLE, null);
        this.activeOwnerUid = prefs.getString(KEY_ACTIVE_OWNER_UID, null);
    }

    public void setActiveCompany(Context context, String companyId, String companyName, String role, String ownerUid) {
        detachActiveCompanyListeners();
        this.activeCompanyId = companyId;
        this.activeCompanyName = companyName;
        this.activeCompanyRole = role;
        this.activeOwnerUid = ownerUid;

        if (context != null) {
            SharedPreferences prefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
            prefs.edit()
                    .putString(KEY_ACTIVE_COMPANY_ID, companyId)
                    .putString(KEY_ACTIVE_COMPANY_NAME, companyName)
                    .putString(KEY_ACTIVE_COMPANY_ROLE, role)
                    .putString(KEY_ACTIVE_OWNER_UID, ownerUid)
                    .putString(KEY_ACTIVE_USER_UID, FirebaseAuth.getInstance().getCurrentUser() == null ? "" : FirebaseAuth.getInstance().getCurrentUser().getUid())
                    .apply();
        }
    }

    public String getActiveCompanyId() {
        return activeCompanyId;
    }

    public String getActiveCompanyName() {
        return activeCompanyName != null ? activeCompanyName : "";
    }

    public String getActiveCompanyRole() {
        return activeCompanyRole != null ? activeCompanyRole : "";
    }

    public String getActiveOwnerUid() {
        return activeOwnerUid;
    }

    public boolean isCurrentOwner() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return false;
        return (activeOwnerUid != null && user.getUid().equals(activeOwnerUid))
                || "Owner".equalsIgnoreCase(activeCompanyRole);
    }

    public boolean hasActiveCompany() {
        return activeCompanyId != null && !activeCompanyId.trim().isEmpty();
    }

    public void showCompanyBanner(Activity activity) {
        if (activity == null || !hasActiveCompany()) return;
        ViewGroup content = activity.findViewById(android.R.id.content);
        LinearLayout column = findVerticalColumn(content);
        if (column == null) return;
        TextView banner = new TextView(activity);
        banner.setText("Company: " + getActiveCompanyName());
        banner.setTextColor(Color.rgb(75, 44, 135));
        banner.setTextSize(14);
        banner.setPadding(0, 8, 0, 10);
        banner.setTag("active-company-banner");
        column.addView(banner, 0);
    }

    private LinearLayout findVerticalColumn(View view) {
        if (view instanceof LinearLayout && ((LinearLayout) view).getOrientation() == LinearLayout.VERTICAL) {
            return (LinearLayout) view;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                LinearLayout found = findVerticalColumn(group.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    /**
     * Routes all database calls to companies/{activeCompanyId}/{path}.
     */
    public DatabaseReference getCompanyReference(String subPath) {
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            throw new IllegalStateException("Authentication required for company data access");
        }
        if (!hasActiveCompany()) {
            throw new IllegalStateException("No active company selected! Cannot access path: " + subPath);
        }
        String cleanPath = subPath.startsWith("/") ? subPath.substring(1) : subPath;
        return FirebaseDatabase.getInstance().getReference("companies/" + activeCompanyId + "/" + cleanPath);
    }

    /**
     * Helper to track database listeners so they can be cleanly detached on switch or logout.
     */
    public void addTrackedListener(DatabaseReference ref, ValueEventListener listener) {
        if (ref != null && listener != null) {
            ref.addValueEventListener(listener);
            activeListeners.add(new ActiveListener(ref, listener));
        }
    }

    public void removeTrackedListeners(DatabaseReference ref) {
        if (ref == null) return;
        for (int i = activeListeners.size() - 1; i >= 0; i--) {
            ActiveListener item = activeListeners.get(i);
            if (item.reference.equals(ref)) {
                item.reference.removeEventListener(item.listener);
                activeListeners.remove(i);
            }
        }
    }

    public void detachActiveCompanyListeners() {
        for (ActiveListener item : activeListeners) {
            try {
                item.reference.removeEventListener(item.listener);
            } catch (Exception ignored) {
            }
        }
        activeListeners.clear();
    }

    public void clearActiveCompany(Context context) {
        detachActiveCompanyListeners();
        this.activeCompanyId = null;
        this.activeCompanyName = null;
        this.activeCompanyRole = null;
        this.activeOwnerUid = null;

        if (context != null) {
            SharedPreferences prefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
            prefs.edit().clear().apply();
        }
    }

    /**
     * Fetches all companies that current user belongs to from userCompanies/{uid}.
     */
    public void fetchUserCompanies(Context context, CompanyFetchCallback callback) {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) {
            if (callback != null) callback.onError("User not signed in");
            return;
        }

        String uid = currentUser.getUid();
        DatabaseReference userCompRef = FirebaseDatabase.getInstance().getReference("userCompanies/" + uid);

        userCompRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (!snapshot.exists() || snapshot.getChildrenCount() == 0) {
                    if (callback != null) callback.onResult(new ArrayList<>());
                    return;
                }

                List<String> companyIds = new ArrayList<>();
                for (DataSnapshot child : snapshot.getChildren()) {
                    if (Boolean.TRUE.equals(child.getValue(Boolean.class))) {
                        companyIds.add(child.getKey());
                    }
                }

                if (companyIds.isEmpty()) {
                    if (callback != null) callback.onResult(new ArrayList<>());
                    return;
                }

                fetchCompanyProfiles(companyIds, uid, callback);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                if (callback != null) callback.onError(error.getMessage());
            }
        });
    }

    private void fetchCompanyProfiles(List<String> companyIds, String uid, CompanyFetchCallback callback) {
        List<Company> result = new ArrayList<>();
        int total = companyIds.size();

        for (String cid : companyIds) {
            DatabaseReference compProfileRef = FirebaseDatabase.getInstance().getReference("companies/" + cid + "/profile");
            compProfileRef.addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot profileSnapshot) {
                                    Company company = profileSnapshot.getValue(Company.class);
                                    if (company == null) {
                                        company = new Company();
                                        company.setCompanyName(profileSnapshot.child("companyName").getValue(String.class));
                                    }
                                    company.setCompanyId(cid);
                                    if (company.getCompanyName() == null || company.getCompanyName().isEmpty()) {
                                        company.setCompanyName("Company " + cid);
                                    }
                                    String ownerUid = profileSnapshot.child("ownerUid").getValue(String.class);
                                    company.setOwnerName(ownerUid);
                                    company.setUserRole(uid.equals(ownerUid) ? "Owner" : "Member");
                                    if (uid.equals(ownerUid)) {
                                        Map<String, Object> directoryEntry = new HashMap<>();
                                        directoryEntry.put("companyName", company.getCompanyName());
                                        directoryEntry.put("ownerName", profileSnapshot.child("ownerName").getValue(String.class));
                                        directoryEntry.put("address", profileSnapshot.child("address").getValue(String.class));
                                        directoryEntry.put("email", profileSnapshot.child("email").getValue(String.class));
                                        FirebaseDatabase.getInstance().getReference("companyDirectory")
                                                .child(cid).setValue(directoryEntry);
                                    }

                                    result.add(company);
                                    if (result.size() == total && callback != null) {
                                        callback.onResult(result);
                                    }
                }

                @Override
                public void onCancelled(@NonNull DatabaseError error) {
                    if (callback != null) callback.onError(error.getMessage());
                }

            });
        }
    }

    /**
     * Appends createdBy / modifiedBy metadata to save maps.
     */
    public static <T> T attachAuditFields(T record, boolean isNewRecord) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String uid = user != null ? user.getUid() : "unknown";
        if (record instanceof Map) {
            @SuppressWarnings("unchecked") Map<String, Object> fields = (Map<String, Object>) record;
            if (isNewRecord && !fields.containsKey("createdBy")) fields.put("createdBy", uid);
            fields.put("modifiedBy", uid);
            return record;
        }
        if (record == null) return null;
        try {
            Class<?> type = record.getClass();
            if (isNewRecord) type.getMethod("setCreatedBy", String.class).invoke(record, uid);
            type.getMethod("setModifiedBy", String.class).invoke(record, uid);
        } catch (Exception ignored) { }
        return record;
    }

    public static Map<String, Object> auditUpdate(String field, Object value) {
        Map<String, Object> update = new HashMap<>();
        update.put(field, value);
        return attachAuditFields(update, false);
    }
}
