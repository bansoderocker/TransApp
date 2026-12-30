package com.project.transapp;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ViewBillFragment extends Fragment {

    private final List<BillRow> bills = new ArrayList<>();
    private final Map<String, String> parties = new HashMap<>(), proprietors = new HashMap<>(), trucks = new HashMap<>();
    private BillAdapter adapter;
    private TextView status;
    private DatabaseReference billsRef;
    private ValueEventListener billsListener;
    private int lookupsPending = 3;
    private LoadingSkeleton.Controller loadingSkeleton;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_view_bill, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        RecyclerView list = view.findViewById(R.id.recyclerViewTrips);
        status = view.findViewById(R.id.bill_status);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new BillAdapter();
        list.setAdapter(adapter);
        loadingSkeleton = LoadingSkeleton.wrap(list);

        FirebaseDatabase db = FirebaseDatabase.getInstance();
        loadNames(CompanyManager.getInstance().getCompanyReference("party"), "partyName", parties);
        loadNames(CompanyManager.getInstance().getCompanyReference("proprietor"), "proprietorName", proprietors);
        loadNames(CompanyManager.getInstance().getCompanyReference("truck"), "truckNumber", trucks);

        billsRef = CompanyManager.getInstance().getCompanyReference("wallet/bills");
        billsListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                bills.clear();
                for (DataSnapshot item : snapshot.getChildren()) {
                    if (Boolean.TRUE.equals(item.child("isTrash").getValue(Boolean.class))) continue;
                    String key = item.getKey();
                    if (key == null) continue;
                    BillRow row = new BillRow();
                    row.id = key;
                    row.party = value(item, "party");
                    row.proprietor = value(item, "proprietor");
                    row.billNo = value(item, "billNo");
                    row.date = value(item, "date");
                    row.particular = item.child("particular").getValue();
                    bills.add(row);
                }
                if (adapter != null) adapter.notifyDataSetChanged();
                if (status != null) status.setText(bills.isEmpty() ? "No bills found." : "");
                if (loadingSkeleton != null) loadingSkeleton.hide();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                if (status != null) status.setText("Could not load bills: " + error.getMessage());
                if (loadingSkeleton != null) loadingSkeleton.hide();
            }
        };
    }

    @Override
    public void onStart() {
        super.onStart();
        if (billsRef != null && billsListener != null) {
            billsRef.addValueEventListener(billsListener);
        }
    }

    @Override
    public void onStop() {
        if (billsRef != null && billsListener != null) {
            billsRef.removeEventListener(billsListener);
        }
        super.onStop();
    }

    private void loadNames(DatabaseReference ref, String preferred, Map<String, String> output) {
        ref.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                for (DataSnapshot item : snapshot.getChildren()) {
                    String name = item.child(preferred).getValue(String.class);
                    if (name == null) name = item.child("name").getValue(String.class);
                    if (name != null && item.getKey() != null) output.put(item.getKey(), name);
                }
                if (--lookupsPending == 0 && adapter != null) adapter.notifyDataSetChanged();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                if (--lookupsPending == 0 && adapter != null) adapter.notifyDataSetChanged();
            }
        });
    }

    private String value(DataSnapshot snapshot, String key) {
        String v = snapshot.child(key).getValue(String.class);
        return v == null ? "" : v;
    }

    private String label(Map<String, String> map, String id) {
        return map.containsKey(id) ? map.get(id) : id;
    }

    private String orDash(String s) {
        return (s == null || s.trim().isEmpty()) ? "?" : s;
    }

    private static class BillRow {
        String id, party, proprietor, billNo, date;
        Object particular;
    }

    private class BillAdapter extends RecyclerView.Adapter<BillAdapter.Holder> {
        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_bill, parent, false);
            return new Holder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull Holder holder, int position) {
            BillRow row = bills.get(position);
            holder.billNo.setText("Bill " + orDash(row.billNo));
            holder.date.setText(orDash(row.date));
            holder.party.setText(orDash(label(parties, row.party)));
            holder.proprietor.setText(orDash(label(proprietors, row.proprietor)));
            holder.details.setText(row.particular == null ? "?" : String.valueOf(row.particular));
        }

        @Override
        public int getItemCount() {
            return bills.size();
        }

        class Holder extends RecyclerView.ViewHolder {
            final TextView billNo, date, party, proprietor, details;

            Holder(View v) {
                super(v);
                billNo = v.findViewById(R.id.tv_bill_no);
                date = v.findViewById(R.id.tv_bill_date);
                party = v.findViewById(R.id.tv_bill_party);
                proprietor = v.findViewById(R.id.tv_bill_proprietor);
                details = v.findViewById(R.id.tv_bill_details);
            }
        }
    }
}
