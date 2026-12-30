package com.project.transapp.Adapter;

import android.content.Context;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.project.transapp.Model.BankTxMapping;
import com.project.transapp.Model.SmsMessage;
import com.project.transapp.R;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class SmsAdapter extends RecyclerView.Adapter<SmsAdapter.ViewHolder> {
    private final Context context;
    private final List<SmsMessage> smsList;
    private final OnSmsClickListener clickListener;
    private final OnRemapClickListener remapListener;
    private final Map<String, BankTxMapping> mappedSmsMap = new HashMap<>();

    public interface OnSmsClickListener {
        void onSmsClick(SmsMessage sms);
    }

    public interface OnRemapClickListener {
        void onRemapClick(SmsMessage sms, BankTxMapping mapping);
    }

    public SmsAdapter(Context context, List<SmsMessage> smsList) {
        this(context, smsList, null, null);
    }

    public SmsAdapter(Context context, List<SmsMessage> smsList, OnSmsClickListener clickListener) {
        this(context, smsList, clickListener, null);
    }

    public SmsAdapter(Context context, List<SmsMessage> smsList, OnSmsClickListener clickListener, OnRemapClickListener remapListener) {
        this.context = context;
        this.smsList = smsList;
        this.clickListener = clickListener;
        this.remapListener = remapListener;
    }

    public void setMappedData(Map<String, BankTxMapping> map) {
        this.mappedSmsMap.clear();
        if (map != null) {
            this.mappedSmsMap.putAll(map);
        }
        notifyDataSetChanged();
    }

    public BankTxMapping getMappingForSms(SmsMessage sms) {
        if (sms == null || mappedSmsMap.isEmpty()) return null;

        if (sms.getId() != null && mappedSmsMap.containsKey(sms.getId())) {
            return mappedSmsMap.get(sms.getId());
        }

        String smsBody = sms.getBody();
        if (smsBody == null || smsBody.trim().isEmpty()) return null;

        String extractedRef = extractTransactionRef(smsBody);
        if (!extractedRef.isEmpty()) {
            if (mappedSmsMap.containsKey(extractedRef)) {
                return mappedSmsMap.get(extractedRef);
            }
            if (mappedSmsMap.containsKey(extractedRef.toLowerCase(Locale.US))) {
                return mappedSmsMap.get(extractedRef.toLowerCase(Locale.US));
            }
            if (mappedSmsMap.containsKey(extractedRef.toUpperCase(Locale.US))) {
                return mappedSmsMap.get(extractedRef.toUpperCase(Locale.US));
            }
        }

        String lowerBody = smsBody.toLowerCase(Locale.US);
        for (BankTxMapping mapping : mappedSmsMap.values()) {
            String txRef = mapping.getTransactionRef();
            if (txRef != null && txRef.trim().length() >= 4) {
                String cleanRef = txRef.trim().toLowerCase(Locale.US);
                if (lowerBody.contains(cleanRef)) {
                    return mapping;
                }
            }
        }

        return null;
    }

    private String extractTransactionRef(String body) {
        if (body == null || body.isEmpty()) return "";

        Pattern pattern = Pattern.compile("(?i)(?:ref(?:erence)?(?:\\s*no|\\s*num|\\s*id)?|utr|txn(?:\\s*id)?|upi\\s*ref(?:\\s*no)?)\\s*[:#.\\-]?\\s*([a-zA-Z0-9]{4,})");
        Matcher matcher = pattern.matcher(body);
        if (matcher.find()) {
            String match = matcher.group(1);
            if (match != null) {
                return match.trim();
            }
        }

        return "";
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_sms, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        SmsMessage sms = smsList.get(position);
        holder.tvSender.setText(sms.getAddress());
        holder.tvDate.setText(sms.getDate());
        holder.tvBody.setText(sms.getBody());

        String type = sms.getType() != null ? sms.getType() : "Credit";
        if (type.equalsIgnoreCase("Debit")) {
            holder.tvSmsType.setText(" DEBIT");
            holder.tvSmsType.setTextColor(Color.parseColor("#FF5252"));
            holder.tvSmsType.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_arrow_down_24, 0, 0, 0);
        } else {
            holder.tvSmsType.setText(" CREDIT");
            holder.tvSmsType.setTextColor(Color.parseColor("#2E7D32"));
            holder.tvSmsType.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_arrow_up_24, 0, 0, 0);
        }

        BankTxMapping mapping = getMappingForSms(sms);

        if (mapping != null) {
            holder.layoutMappedInfo.setVisibility(View.VISIBLE);
            holder.tvMappedBadge.setText(mapping.getProprietorShortName());
            boolean partyNotFound = "Not found".equalsIgnoreCase(mapping.getPartyName());
            holder.tvMappedParty.setText("Party: " + mapping.getPartyName());
            holder.tvMappedParty.setTextColor(partyNotFound
                    ? Color.RED : ContextCompat.getColor(context, R.color.text_primary));

            holder.btnRemap.setOnClickListener(v -> {
                if (remapListener != null) {
                    remapListener.onRemapClick(sms, mapping);
                }
            });

            holder.itemView.setOnClickListener(v -> {
                if (remapListener != null) {
                    remapListener.onRemapClick(sms, mapping);
                } else if (clickListener != null) {
                    clickListener.onSmsClick(sms);
                }
            });
        } else {
            holder.layoutMappedInfo.setVisibility(View.GONE);
            holder.itemView.setOnClickListener(v -> {
                if (clickListener != null) {
                    clickListener.onSmsClick(sms);
                }
            });
        }
    }

    @Override
    public int getItemCount() {
        return smsList.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvSender, tvDate, tvBody, tvSmsType, tvMappedBadge, tvMappedParty;
        View layoutMappedInfo;
        MaterialButton btnRemap;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvSender = itemView.findViewById(R.id.tv_sender);
            tvDate = itemView.findViewById(R.id.tv_date);
            tvBody = itemView.findViewById(R.id.tv_body);
            tvSmsType = itemView.findViewById(R.id.tv_sms_type);
            layoutMappedInfo = itemView.findViewById(R.id.layout_mapped_info);
            tvMappedBadge = itemView.findViewById(R.id.tv_mapped_badge);
            tvMappedParty = itemView.findViewById(R.id.tv_mapped_party);
            btnRemap = itemView.findViewById(R.id.btn_remap);
        }
    }
}
