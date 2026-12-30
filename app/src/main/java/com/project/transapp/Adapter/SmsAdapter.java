package com.project.transapp.Adapter;

import android.content.Context;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.project.transapp.Model.SmsMessage;
import com.project.transapp.R;

import java.util.List;

public class SmsAdapter extends RecyclerView.Adapter<SmsAdapter.ViewHolder> {
    private final Context context;
    private final List<SmsMessage> smsList;
    private final OnSmsClickListener clickListener;

    public interface OnSmsClickListener {
        void onSmsClick(SmsMessage sms);
    }

    public SmsAdapter(Context context, List<SmsMessage> smsList) {
        this(context, smsList, null);
    }

    public SmsAdapter(Context context, List<SmsMessage> smsList, OnSmsClickListener clickListener) {
        this.context = context;
        this.smsList = smsList;
        this.clickListener = clickListener;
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

        holder.itemView.setOnClickListener(v -> {
            if (clickListener != null) {
                clickListener.onSmsClick(sms);
            }
        });
    }

    @Override
    public int getItemCount() {
        return smsList.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvSender, tvDate, tvBody, tvSmsType;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvSender = itemView.findViewById(R.id.tv_sender);
            tvDate = itemView.findViewById(R.id.tv_date);
            tvBody = itemView.findViewById(R.id.tv_body);
            tvSmsType = itemView.findViewById(R.id.tv_sms_type);
        }
    }
}
