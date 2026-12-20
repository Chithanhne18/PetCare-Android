package com.example.petcare.fragment;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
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
import com.example.petcare.receiver.ScheduleAlarmReceiver;
import com.example.petcare.util.DateStatusHelper;
import com.example.petcare.util.ScheduleAlarmHelper;
import com.example.petcare.util.SessionManager;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * Tab 2: Lịch chăm sóc định kỳ và Sổ tiêm chủng.
 * Áp dụng cách bắt sự kiện thứ 3 thầy dạy: implements View.OnClickListener.
 */
public class CareScheduleFragment extends Fragment implements View.OnClickListener {

    private TextView tvSummary, tvEmpty;
    private Button btnAll, btnToday, btnOverdue, btnDone, btnTestAlarm;
    private ListView lvSchedules;
    private FloatingActionButton fabAdd;

    private CareScheduleDAO scheduleDAO;
    private SessionManager sessionManager;
    private CareScheduleAdapter adapter;
    private List<CareSchedule> schedules = new ArrayList<>();
    private int currentFilter = CareScheduleDAO.FILTER_ALL;
    private PetsFragment.OnDataChangedListener dataChangedListener;
    private ActivityResultLauncher<String> notifPermissionLauncher;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        notifPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                granted -> {
                    if (granted) {
                        triggerTestAlarmWithDialog();
                    } else {
                        Toast.makeText(requireContext(), "Cần cấp quyền Thông báo để phát chuông báo thức", Toast.LENGTH_SHORT).show();
                    }
                }
        );
    }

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
        btnTestAlarm = view.findViewById(R.id.btnTestAlarm);
        lvSchedules = view.findViewById(R.id.lvSchedules);
        fabAdd = view.findViewById(R.id.fabAddSchedule);

        // Đăng ký sự kiện click chung bằng implements View.OnClickListener
        btnAll.setOnClickListener(this);
        btnToday.setOnClickListener(this);
        btnOverdue.setOnClickListener(this);
        btnDone.setOnClickListener(this);
        btnTestAlarm.setOnClickListener(this);
        fabAdd.setOnClickListener(this);

        scheduleDAO = new CareScheduleDAO(requireContext());
        sessionManager = new SessionManager(requireContext());
        adapter = new CareScheduleAdapter(requireContext(), schedules, new CareScheduleAdapter.OnScheduleActionListener() {
            @Override
            public void onToggleDone(CareSchedule schedule, boolean isDone) {
                if (isDone && DateStatusHelper.getStatusCode(schedule.getDueDate(), schedule.getDueTime(), false) == DateStatusHelper.STATUS_OVERDUE) {
                    Toast.makeText(requireContext(), "Lịch đã quá hạn, vui lòng dời lịch hoặc xóa", Toast.LENGTH_SHORT).show();
                    refreshData();
                    return;
                }
                scheduleDAO.updateDoneStatus(schedule.getId(), isDone);
                schedule.setIsDone(isDone ? 1 : 0);
                String nextInfo = "";
                if (isDone) {
                    ScheduleAlarmHelper.cancelAlarm(requireContext(), schedule.getId());
                    nextInfo = createNextRepeatIfNeeded(schedule);
                } else {
                    ScheduleAlarmHelper.scheduleAlarm(requireContext(), schedule);
                }
                boolean nowOverdue = !isDone && DateStatusHelper.isDateTimeInPast(schedule.getDueDate(), schedule.getDueTime());
                String msg = isDone
                        ? (nextInfo.isEmpty() ? "Đã đánh dấu hoàn thành" : "Đã xong · Tự tạo kỳ lặp tiếp: " + nextInfo)
                        : (nowOverdue ? "Lịch đã qua giờ hẹn - chuyển sang mục Quá hạn" : "Đã mở lại lịch hẹn");
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
                refreshData();
                if (dataChangedListener != null) {
                    dataChangedListener.onPetOrScheduleChanged();
                }
            }

            @Override
            public void onResolveOverdue(CareSchedule schedule) {
                showOverdueActionDialog(schedule);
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
                        ScheduleAlarmHelper.cancelAlarm(requireContext(), selected.getId());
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
        } else if (id == R.id.btnTestAlarm) {
            if (ScheduleAlarmReceiver.isRinging()) {
                ScheduleAlarmHelper.stopActiveAlarm(requireContext());
                updateAlarmButtonState();
                Toast.makeText(requireContext(), "Đã tắt chuông báo thức", Toast.LENGTH_SHORT).show();
                return;
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    && ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            } else {
                triggerTestAlarmWithDialog();
            }
        } else if (id == R.id.fabAddSchedule) {
            startActivity(new Intent(requireContext(), AddEditScheduleActivity.class));
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        ScheduleAlarmReceiver.setOnRingingChangedListener(this::updateAlarmButtonState);
        updateAlarmButtonState();
        updateFilterButtons();
        refreshData();
    }

    @Override
    public void onPause() {
        super.onPause();
        ScheduleAlarmReceiver.setOnRingingChangedListener(null);
    }

    private void triggerTestAlarmWithDialog() {
        ScheduleAlarmHelper.testAlarmNow(requireContext());
        updateAlarmButtonState();
        String msg = ScheduleAlarmReceiver.isAlarmVolumeZero(requireContext())
                ? "Âm lượng Báo thức trên máy đang tắt! Hãy tăng âm lượng Báo thức để nghe chuông.\n\nBấm \"Tắt chuông\" bên dưới hoặc trên thông báo để dừng."
                : "Chuông đang phát lặp lại theo âm lượng Báo thức.\n\nBấm \"Tắt chuông\" bên dưới, trên thông báo hoặc gạt Đã hoàn thành để tắt ngay.";
        new AlertDialog.Builder(requireContext())
                .setTitle("Chuông báo thức đang kêu")
                .setMessage(msg)
                .setPositiveButton("Tắt chuông", (d, w) -> {
                    ScheduleAlarmHelper.stopActiveAlarm(requireContext());
                    updateAlarmButtonState();
                    Toast.makeText(requireContext(), "Đã tắt chuông báo thức", Toast.LENGTH_SHORT).show();
                })
                .setOnCancelListener(d -> {
                    ScheduleAlarmHelper.stopActiveAlarm(requireContext());
                    updateAlarmButtonState();
                })
                .show();
    }

    private void updateAlarmButtonState() {
        if (!isAdded() || btnTestAlarm == null) return;
        boolean ringing = ScheduleAlarmReceiver.isRinging();
        btnTestAlarm.setText(ringing ? "Tắt chuông" : "Thử chuông");
        btnTestAlarm.setBackgroundTintList(ContextCompat.getColorStateList(
                requireContext(), ringing ? R.color.danger : R.color.primary_dark));
    }

    public void refreshData() {
        if (scheduleDAO == null || adapter == null || sessionManager == null || !isAdded()) return;
        int userId = sessionManager.getUserId();
        schedules = scheduleDAO.getSchedules(userId, currentFilter);
        adapter.updateData(schedules);

        int[] counts = scheduleDAO.getScheduleCounts(userId);
        tvSummary.setText(counts[0] + " đang chờ · " + counts[1] + " quá hạn · " + counts[2] + " đã xong");

        tvEmpty.setVisibility(schedules.isEmpty() ? View.VISIBLE : View.GONE);
        lvSchedules.setVisibility(schedules.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private String createNextRepeatIfNeeded(CareSchedule completed) {
        if (completed.getRepeatDays() <= 0) return "";
        if (scheduleDAO.hasOpenScheduleForPetAndTitle(completed.getPetId(), completed.getTitle())) {
            return "";
        }
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(DateStatusHelper.parseDateMillis(completed.getDueDate()));
        cal.add(Calendar.DAY_OF_YEAR, completed.getRepeatDays());
        while (DateStatusHelper.isDateTimeInPast(
                DateStatusHelper.formatDate(cal.getTimeInMillis()), completed.getDueTime())) {
            cal.add(Calendar.DAY_OF_YEAR, completed.getRepeatDays());
        }
        String nextDate = DateStatusHelper.formatDate(cal.getTimeInMillis());
        CareSchedule next = new CareSchedule(
                0, completed.getPetId(), completed.getPetName(), completed.getCategory(),
                completed.getTitle(), nextDate, completed.getDueTime(),
                completed.getIsImportant(), 0, completed.getRepeatDays(), completed.getNote()
        );
        long newId = scheduleDAO.insertSchedule(next);
        next.setId((int) newId);
        ScheduleAlarmHelper.scheduleAlarm(requireContext(), next);
        return nextDate;
    }

    private void showOverdueActionDialog(CareSchedule schedule) {
        String[] options = {"Dời sang ngày giờ mới", "Xóa lịch quá hạn"};
        new AlertDialog.Builder(requireContext())
                .setTitle("Xử lý lịch quá hạn")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        Intent intent = new Intent(requireContext(), AddEditScheduleActivity.class);
                        intent.putExtra(AddEditScheduleActivity.EXTRA_SCHEDULE, schedule);
                        startActivity(intent);
                    } else {
                        new AlertDialog.Builder(requireContext())
                                .setTitle("Xác nhận xóa")
                                .setMessage("Bạn có chắc muốn xóa lịch quá hạn \"" + schedule.getTitle() + "\"?")
                                .setPositiveButton("Xóa", (d, w) -> {
                                    ScheduleAlarmHelper.cancelAlarm(requireContext(), schedule.getId());
                                    scheduleDAO.deleteSchedule(schedule.getId());
                                    refreshData();
                                    if (dataChangedListener != null) {
                                        dataChangedListener.onPetOrScheduleChanged();
                                    }
                                    Toast.makeText(requireContext(), "Đã xóa lịch quá hạn", Toast.LENGTH_SHORT).show();
                                })
                                .setNegativeButton("Hủy", null)
                                .show();
                    }
                })
                .setNegativeButton("Đóng", null)
                .show();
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
