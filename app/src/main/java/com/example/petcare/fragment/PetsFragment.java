package com.example.petcare.fragment;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.example.petcare.R;
import com.example.petcare.activity.AddEditPetActivity;
import com.example.petcare.adapter.PetAdapter;
import com.example.petcare.database.PetDAO;
import com.example.petcare.model.Pet;
import com.example.petcare.util.ScheduleAlarmHelper;
import com.example.petcare.util.SessionManager;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.ArrayList;
import java.util.List;

/**
 * Tab 1: Danh sách thú cưng bằng ListView nâng cao + SQLite + Tìm kiếm.
 * Giao tiếp cập nhật số liệu sang các Fragment khác qua interface gắn với MainActivity.
 */
public class PetsFragment extends Fragment {

    public interface OnDataChangedListener {
        void onPetOrScheduleChanged();
    }

    private ListView lvPets;
    private TextView tvPetsSummary;
    private TextView tvPetsEmpty;
    private EditText edtSearchPet;
    private FloatingActionButton fabAddPet;

    private PetDAO petDAO;
    private SessionManager sessionManager;
    private PetAdapter petAdapter;
    private List<Pet> petList = new ArrayList<>();
    private OnDataChangedListener dataChangedListener;

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        if (context instanceof OnDataChangedListener) {
            dataChangedListener = (OnDataChangedListener) context;
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_pets, container, false);

        lvPets = view.findViewById(R.id.lvPets);
        tvPetsSummary = view.findViewById(R.id.tvPetsSummary);
        tvPetsEmpty = view.findViewById(R.id.tvPetsEmpty);
        edtSearchPet = view.findViewById(R.id.edtSearchPet);
        fabAddPet = view.findViewById(R.id.fabAddPet);

        petDAO = new PetDAO(requireContext());
        sessionManager = new SessionManager(requireContext());
        petAdapter = new PetAdapter(requireContext(), petList);
        petAdapter.setOnStatusToggleListener(pet -> {
            boolean nextState = !pet.isCaredToday();
            petDAO.updateCareStatus(pet.getId(), nextState);
            Toast.makeText(requireContext(),
                    nextState
                            ? "Đã hoàn thành chăm sóc cho " + pet.getName() + " hôm nay!"
                            : "Đã chuyển " + pet.getName() + " về cần chăm sóc",
                    Toast.LENGTH_SHORT).show();
            loadPets(edtSearchPet.getText().toString());
            notifyParentChanged();
        });
        lvPets.setAdapter(petAdapter);

        fabAddPet.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), AddEditPetActivity.class)));

        lvPets.setOnItemClickListener((parent, itemView, position, id) -> {
            Pet selected = petList.get(position);
            Intent intent = new Intent(requireContext(), AddEditPetActivity.class);
            intent.putExtra(AddEditPetActivity.EXTRA_PET, selected);
            startActivity(intent);
        });

        lvPets.setOnItemLongClickListener((parent, itemView, position, id) -> {
            showQuickActions(petList.get(position));
            return true;
        });

        edtSearchPet.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                loadPets(s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (edtSearchPet != null) {
            loadPets(edtSearchPet.getText().toString());
        }
        notifyParentChanged();
    }

    public void loadPets(String keyword) {
        if (petDAO == null || petAdapter == null || sessionManager == null) return;
        int userId = sessionManager.getUserId();
        petList = (keyword == null || keyword.trim().isEmpty())
                ? petDAO.getAllPets(userId)
                : petDAO.searchPets(userId, keyword);
        petAdapter.updateData(petList);

        int total = petDAO.countPets(userId);
        int uncared = petDAO.countUncaredPets(userId);
        tvPetsSummary.setText("Đang quản lý " + total + " bé · " + uncared + " bé cần chăm sóc hôm nay");

        if (total == 0 && (keyword == null || keyword.trim().isEmpty())) {
            tvPetsEmpty.setText("Chưa có thú cưng nào.\nNhấn nút + ở góc dưới phải để thêm bé đầu tiên!");
        } else {
            tvPetsEmpty.setText("Không tìm thấy thú cưng phù hợp.");
        }
        tvPetsEmpty.setVisibility(petList.isEmpty() ? View.VISIBLE : View.GONE);
        lvPets.setVisibility(petList.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void showQuickActions(Pet pet) {
        String toggleText = pet.isCaredToday()
                ? "Đánh dấu chưa chăm sóc hôm nay"
                : "Đánh dấu đã chăm sóc hôm nay";
        String[] options = new String[]{toggleText, "Chỉnh sửa hồ sơ", "Xóa thú cưng"};

        new AlertDialog.Builder(requireContext())
                .setTitle(pet.getName())
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        petDAO.updateCareStatus(pet.getId(), !pet.isCaredToday());
                        Toast.makeText(requireContext(), "Đã cập nhật trạng thái", Toast.LENGTH_SHORT).show();
                        loadPets(edtSearchPet.getText().toString());
                        notifyParentChanged();
                    } else if (which == 1) {
                        Intent intent = new Intent(requireContext(), AddEditPetActivity.class);
                        intent.putExtra(AddEditPetActivity.EXTRA_PET, pet);
                        startActivity(intent);
                    } else if (which == 2) {
                        new AlertDialog.Builder(requireContext())
                                .setTitle("Xác nhận xóa")
                                .setMessage("Xóa hồ sơ của " + pet.getName() + " sẽ đồng thời xóa các lịch chăm sóc liên quan. Tiếp tục?")
                                .setPositiveButton("Xóa", (d, w) -> {
                                    ScheduleAlarmHelper.cancelAlarmsForPet(
                                            requireContext(), Math.max(1, sessionManager.getUserId()), pet.getId());
                                    petDAO.deletePet(pet.getId());
                                    Toast.makeText(requireContext(), "Đã xóa " + pet.getName(), Toast.LENGTH_SHORT).show();
                                    loadPets(edtSearchPet.getText().toString());
                                    notifyParentChanged();
                                })
                                .setNegativeButton("Hủy", null)
                                .show();
                    }
                })
                .show();
    }

    private void notifyParentChanged() {
        if (dataChangedListener != null) {
            dataChangedListener.onPetOrScheduleChanged();
        }
    }
}
