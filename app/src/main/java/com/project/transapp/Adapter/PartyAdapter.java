package com.project.transapp.Adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.project.transapp.Model.Party;
import com.project.transapp.R;

import java.util.List;

public class PartyAdapter extends RecyclerView.Adapter<PartyAdapter.ViewHolder> {
    private final Context context;
    private final List<Party> tripList;
    private final OnEditClickListener editClickListener;
    private final OnDeleteClickListener deleteClickListener;

    public PartyAdapter(Context context, List<Party> tripList, OnEditClickListener editClickListener, OnDeleteClickListener deleteClickListener) {
        this.context = context;
        this.tripList = tripList;
        this.editClickListener = editClickListener;
        this.deleteClickListener = deleteClickListener;
    }

    public interface OnEditClickListener {
        void onEditClick(int position);
    }

    public interface OnDeleteClickListener {
        void onDeleteClick(int position);
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        // Use the RecyclerView's themed context so theme attributes resolve correctly.
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_party, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Party trip = tripList.get(position);
        holder.tv_partyName.setText(trip.getPartyName());
        holder.tv_pageNumber.setText(trip.getDisplayPageNumbersText());
        if (trip.getRemark() != null && !trip.getRemark().trim().isEmpty()) {
            holder.tv_remark.setVisibility(View.VISIBLE);
            holder.tv_remark.setText(trip.getRemark());
        } else {
            holder.tv_remark.setVisibility(View.GONE);
        }
        holder.iv_editButton.setOnClickListener(v -> {
            if (editClickListener != null) {
                editClickListener.onEditClick(position);
            }
        });
        holder.iv_deleteButton.setOnClickListener(v -> {
            if (deleteClickListener != null) {
                deleteClickListener.onDeleteClick(holder.getAdapterPosition());
            }
        });
    }

    @Override
    public int getItemCount() {
        return tripList.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tv_pageNumber, tv_partyName, tv_remark;
        ImageView iv_editButton, iv_deleteButton;
        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tv_pageNumber = itemView.findViewById(R.id.tv_pageNumber);
            tv_partyName = itemView.findViewById(R.id.tv_partyName);
            tv_remark = itemView.findViewById(R.id.tv_remark);
            iv_editButton = itemView.findViewById(R.id.editButton);
            iv_deleteButton = itemView.findViewById(R.id.deleteButton);
        }
    }
}
