package com.example.petcare.fragment;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.petcare.R;
import com.example.petcare.activity.AddEditScheduleActivity;
import com.example.petcare.adapter.CareScheduleAdapter;
import com.example.petcare.database.CareScheduleDAO;
import com.example.petcare.model.CareSchedule;
import com.example.petcare.util.SessionManager;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.ArrayList;
import java.util.List;

/**
 * Tab 2: Lịch chăm sóc định kỳ và Sổ tiêm chủng.
 * Áp dụng cách bắt sự kiện thứ 3 thầy dạy: implements View.OnClickListener.
 */
public class CareScheduleFragment extends Fragment implements View.OnClickListener {

    private TextView tvSummary, tvEmpty;
    private Button btnAll, btnToday, btnOverdue, btnDone;
    private ListView lvSchedules;
    private FloatingActionButton fabAdd;

    private CareScheduleDAO scheduleDAO;
    private SessionManager sessionManager;
    private CareScheduleAdapter adapter;
    private List<CareSchedule> schedules = new ArrayList<>();
    private int currentFilter = CareScheduleDAO.FILTER_ALL;
    private PetsFragment.OnDataChangedListener dataChangedListener;

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        if (context instanceof PetsFragment.OnDataChangedListener) {
            dataChangedListener = (PetsFragment.OnDataChangedListener) context;
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_schedule, container, false);

        tvSummary = view.findViewById(R.id.tvScheduleSummary);
        tvEmpty = view.findViewById(R.id.tvScheduleEmpty);
        btnAll = view.findViewById(R.id.btnFilterAll);
        btnToday = view.findViewById(R.id.btnFilterToday);
        btnOverdue = view.findViewById(R.id.btnFilterOverdue);
        btnDone = view.findViewById(R.id.btnFilterDone);
        lvSchedules = view.findViewById(R.id.lvSchedules);
        fabAdd = view.findViewById(R.id.fabAddSchedule);

        // Đăng ký sự kiện click chung bằng implements View.OnClickListener
        btnAll.setOnClickListener(this);
        btnToday.setOnClickListener(this);
        btnOverdue.setOnClickListener(this);
        btnDone.setOnClickListener(this);
        fabAdd.setOnClickListener(this);

        scheduleDAO = new CareScheduleDAO(requireContext());
        sessionManager = new SessionManager(requireContext());
        adapter = new CareScheduleAdapter(requireContext(), schedules, (schedule, isDone) -> {
            scheduleDAO.updateDoneStatus(schedule.getId(), isDone);
            Toast.makeText(requireContext(),
                    isDone ? "Đã đánh dấu hoàn thành" : "Đã mở lại lịch hẹn",
                    Toast.LENGTH_SHORT).show();
            refreshData();
            if (dataChangedListener != null) {
                dataChangedListener.onPetOrScheduleChanged();
            }
        });
        lvSchedules.setAdapter(adapter);

        lvSchedules.setOnItemClickListener((parent, itemView, position, id) -> {
            CareSchedule selected = schedules.get(position);
            Intent intent = new Intent(requireContext(), AddEditScheduleActivity.class);
            intent.putExtra(AddEditScheduleActivity.EXTRA_SCHEDULE, selected);
            startActivity(intent);
        });

        lvSchedules.setOnItemLongClickListener((parent, itemView, position, id) -> {
            CareSchedule selected = schedules.get(position);
            new AlertDialog.Builder(requireContext())
                    .setTitle("Xóa lịch hẹn")
                    .setMessage("Bạn có chắc muốn xóa lịch \"" + selected.getTitle() + "\"?")
                    .setPositiveButton("Xóa", (d, w) -> {
                        scheduleDAO.deleteSchedule(selected.getId());
                        refreshData();
                        if (dataChangedListener != null) {
                            dataChangedListener.onPetOrScheduleChanged();
                        }
                        Toast.makeText(requireContext(), "Đã xóa lịch hẹn", Toast.LENGTH_SHORT).show();
                    })
                    .setNegativeButton("Hủy", null)
                    .show();
            return true;
        });

        return view;
    }

    @Override
    public void onClick(View v) {
        int id = v.getId();
        if (id == R.id.btnFilterAll) {
            currentFilter = CareScheduleDAO.FILTER_ALL;
            updateFilterButtons();
            refreshData();
        } else if (id == R.id.btnFilterToday) {
            currentFilter = CareScheduleDAO.FILTER_TODAY;
            updateFilterButtons();
            refreshData();
        } else if (id == R.id.btnFilterOverdue) {
            currentFilter = CareScheduleDAO.FILTER_OVERDUE;
            updateFilterButtons();
            refreshData();
        } else if (id == R.id.btnFilterDone) {
            currentFilter = CareScheduleDAO.FILTER_DONE;
            updateFilterButtons();
            refreshData();
        } else if (id == R.id.fabAddSchedule) {
            startActivity(new Intent(requireContext(), AddEditScheduleActivity.class));
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        updateFilterButtons();
        refreshData();
    }

    public void refreshData() {
        if (scheduleDAO == null || adapter == null || sessionManager == null || !isAdded()) return;
        int userId = sessionManager.getUserId();
        schedules = scheduleDAO.getSchedules(userId, currentFilter);
        adapter.updateData(schedules);

        int pending = scheduleDAO.countPendingSchedules(userId);
        int done = scheduleDAO.countDoneSchedules(userId);
        tvSummary.setText(pending + " việc đang chờ · " + done + " việc đã xong");

        tvEmpty.setVisibility(schedules.isEmpty() ? View.VISIBLE : View.GONE);
        lvSchedules.setVisibility(schedules.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void updateFilterButtons() {
        if (!isAdded()) return;
        styleChip(btnAll, currentFilter == CareScheduleDAO.FILTER_ALL);
        styleChip(btnToday, currentFilter == CareScheduleDAO.FILTER_TODAY);
        styleChip(btnOverdue, currentFilter == CareScheduleDAO.FILTER_OVERDUE);
        styleChip(btnDone, currentFilter == CareScheduleDAO.FILTER_DONE);
    }

    private void styleChip(Button btn, boolean active) {
        if (active) {
            btn.setBackgroundTintList(ContextCompat.getColorStateList(requireContext(), R.color.primary));
            btn.setTextColor(ContextCompat.getColor(requireContext(), R.color.white));
        } else {
            btn.setBackgroundTintList(ContextCompat.getColorStateList(requireContext(), R.color.primary_soft));
            btn.setTextColor(ContextCompat.getColor(requireContext(), R.color.primary_dark));
        }
    }
}
