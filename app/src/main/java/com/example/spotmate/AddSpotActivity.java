package com.example.spotmate;

import android.content.Intent;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

// 참고 UI의 스팟 올리기 화면과 실제 등록 기능을 연결
public class AddSpotActivity extends AppCompatActivity {
    private Uri selectedUri;
    private String selectedType;
    private String selectedMood = "☺ 기분 좋음";
    private double selectedLatitude;
    private double selectedLongitude;
    private boolean locationSelected;
    private boolean saving;

    private ImageView mediaPreview;
    private VideoView videoPreview;
    private View mediaPlaceholder;
    private TextView placeInput;
    private EditText commentInput, tagsInput;
    private TextView moodLabel;

    private final ActivityResultLauncher<String[]> mediaPicker = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri == null) return;
                String type = getContentResolver().getType(uri);
                if (type == null || (!type.startsWith("image/") && !type.startsWith("video/"))) {
                    Toast.makeText(this, "사진 또는 동영상 파일을 선택해 주세요.", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (type.startsWith("video/") && getVideoDuration(uri) > 3000) {
                    Toast.makeText(this, "동영상은 3초 이하만 등록할 수 있어요.", Toast.LENGTH_LONG).show();
                    return;
                }
                selectedUri = uri;
                selectedType = type.startsWith("video/") ? "VIDEO" : "PHOTO";
                showPreview(uri);
            });

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_spot);

        mediaPreview = findViewById(R.id.mediaPreview);
        videoPreview = findViewById(R.id.videoPreview);
        mediaPlaceholder = findViewById(R.id.mediaPlaceholder);
        placeInput = findViewById(R.id.placeNameInput);
        commentInput = findViewById(R.id.commentInput);
        tagsInput = findViewById(R.id.tagsInput);
        moodLabel = findViewById(R.id.moodLabel);

        findViewById(R.id.backButton).setOnClickListener(v -> finish());
        findViewById(R.id.mediaPickButton).setOnClickListener(v -> showMediaPicker());
        findViewById(R.id.saveSpotButton).setOnClickListener(v -> saveSpot());

        findViewById(R.id.pickLocation).setOnClickListener(v -> requestLocation(false));
        findViewById(R.id.navHome).setOnClickListener(v -> finish());
        findViewById(R.id.navSocial).setOnClickListener(v -> {setResult(2);finish();});
        findViewById(R.id.navAdd).setOnClickListener(v -> {});
        mediaPreview.setOnClickListener(v -> showMediaPicker());
        videoPreview.setOnClickListener(v -> showMediaPicker());
        setupMood(R.id.moodGreat, "😆 최고야");
        setupMood(R.id.moodGood, "☺ 기분 좋음");
        setupMood(R.id.moodSoso, "😐 그저 그래");
        setupMood(R.id.moodBad, "😣 별로야");
        setupMood(R.id.moodTired, "😪 피곤해");
        updateMoodButtons();

        commentInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                ((TextView)findViewById(R.id.commentCount)).setText(s.length() + "/150");
            }
            @Override public void afterTextChanged(Editable s) { }
        });
    }

    private void showMediaPicker() {
        String[] choices = {"사진 선택", "동영상 선택 (3초 이하)"};
        new AlertDialog.Builder(this)
                .setTitle("미디어 선택")
                .setItems(choices, (dialog, which) -> {
                    if (which == 0) mediaPicker.launch(new String[]{"image/*"});
                    else mediaPicker.launch(new String[]{"video/*"});
                }).show();
    }

    private final ActivityResultLauncher<String[]> permission = registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> { if(NearbyLocation.allowed(this)) requestLocation(false); else Toast.makeText(this,"위치 권한이 필요해요.",Toast.LENGTH_LONG).show(); });
    private void requestLocation(boolean save) {
        if(!NearbyLocation.allowed(this)){permission.launch(new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION,android.Manifest.permission.ACCESS_COARSE_LOCATION});return;}
        Toast.makeText(this,"현재 위치 확인 중…",Toast.LENGTH_SHORT).show();
        NearbyLocation.get(this, location -> {if(isFinishing() || isDestroyed())return; if(location==null){Toast.makeText(this,"현재 위치를 확인할 수 없어요. 위치 설정을 확인해 주세요.",Toast.LENGTH_LONG).show();return;} if(save){if(!NearbyLocation.within(location,selectedLatitude,selectedLongitude)){Toast.makeText(this,"현재 위치에서 5km 이내만 등록할 수 있어요.",Toast.LENGTH_LONG).show();return;} persistSpot();}else showMapPicker(location);});
    }
    // 지도에서 선택한 실제 좌표를 저장하며 허용 범위를 원으로 표시
    private void showMapPicker(android.location.Location location){
        com.google.android.gms.maps.MapView mv=new com.google.android.gms.maps.MapView(this);
        mv.onCreate(null); mv.onStart(); mv.onResume();
        android.widget.LinearLayout panel=new android.widget.LinearLayout(this);panel.setOrientation(1);
        TextView hint=new TextView(this);hint.setText("현재 위치에서 5km 이내의 지도를 터치하세요.");panel.addView(hint);
        panel.addView(mv,new android.widget.LinearLayout.LayoutParams(-1,(int)(getResources().getDisplayMetrics().density*340)));
        final com.google.android.gms.maps.model.LatLng[] chosen={null};
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("장소 선택").setView(panel).setNegativeButton("취소",null).setPositiveButton("선택",(d,w)->{if(chosen[0]!=null){selectedLatitude=chosen[0].latitude;selectedLongitude=chosen[0].longitude;locationSelected=true;placeInput.setText(String.format(java.util.Locale.KOREA,"선택 위치 %.5f, %.5f",selectedLatitude,selectedLongitude));}}).create();
        dialog.setOnDismissListener(d->{mv.onPause();mv.onStop();mv.onDestroy();});dialog.show();dialog.getButton(-1).setEnabled(false);
        mv.getMapAsync(map->{if(!dialog.isShowing())return;com.google.android.gms.maps.model.LatLng center=new com.google.android.gms.maps.model.LatLng(location.getLatitude(),location.getLongitude());map.moveCamera(com.google.android.gms.maps.CameraUpdateFactory.newLatLngZoom(center,14));map.addCircle(new com.google.android.gms.maps.model.CircleOptions().center(center).radius(NearbyLocation.LIMIT).strokeColor(0xFF456B16).fillColor(0x22456B16));map.addMarker(new com.google.android.gms.maps.model.MarkerOptions().position(center).title("현재 위치"));final com.google.android.gms.maps.model.Marker[] pin={null};map.setOnMapClickListener(point->{if(!NearbyLocation.within(location,point.latitude,point.longitude)){hint.setText("선택 불가: 현재 위치에서 너무 멀어요.");chosen[0]=null;dialog.getButton(-1).setEnabled(false);if(pin[0]!=null)pin[0].remove();return;}chosen[0]=point;if(pin[0]!=null)pin[0].remove();pin[0]=map.addMarker(new com.google.android.gms.maps.model.MarkerOptions().position(point).title("선택한 장소"));float[] distance=new float[1];android.location.Location.distanceBetween(center.latitude,center.longitude,point.latitude,point.longitude,distance);hint.setText("현재 위치에서 약 "+Math.round(distance[0])+"m");dialog.getButton(-1).setEnabled(true);});});
    }

    private void setupMood(int id, String mood) {
        findViewById(id).setOnClickListener(v -> {
            selectedMood = mood;
            updateMoodButtons();
        });
    }

    private void updateMoodButtons() {
        int[] ids = {R.id.moodGreat, R.id.moodGood, R.id.moodSoso, R.id.moodBad, R.id.moodTired};
        String[] labels = {"😆 최고야", "☺ 기분 좋음", "😐 그저 그래", "😣 별로야", "😪 피곤해"};
        moodLabel.setText(selectedMood);
        for (int i = 0; i < ids.length; i++) {
            MaterialButton button = findViewById(ids[i]);
            boolean selected = labels[i].equals(selectedMood);
            button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(selected ? 0xFFEAF0E2 : 0xFFFFFFFF));
            button.setStrokeColor(android.content.res.ColorStateList.valueOf(selected ? 0xFF456B16 : 0xFFD8D8D0));
            button.setStrokeWidth(selected ? 2 : 1);
        }
    }

    private void showPreview(Uri uri) {
        mediaPlaceholder.setVisibility(View.GONE);
        if ("PHOTO".equals(selectedType)) {
            videoPreview.setVisibility(View.GONE);
            mediaPreview.setVisibility(View.VISIBLE);
            mediaPreview.setImageURI(uri);
        } else {
            mediaPreview.setVisibility(View.GONE);
            videoPreview.setVisibility(View.VISIBLE);
            videoPreview.setVideoURI(uri);
            videoPreview.setOnPreparedListener(mp -> {
                mp.setLooping(true);
                videoPreview.start();
            });
        }
    }

    private long getVideoDuration(Uri uri) {
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try {
            retriever.setDataSource(this, uri);
            String duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            return duration == null ? Long.MAX_VALUE : Long.parseLong(duration);
        } catch (Exception e) {
            return Long.MAX_VALUE;
        } finally {
            try { retriever.release(); } catch (Exception ignored) { }
        }
    }

    private String copyMediaToInternalStorage(Uri uri) throws Exception {
        File directory = new File(getFilesDir(), "spot_media");
        if (!directory.exists() && !directory.mkdirs()) throw new Exception("미디어 저장 폴더를 만들 수 없습니다.");
        String extension = "VIDEO".equals(selectedType) ? ".mp4" : ".img";
        File destination = new File(directory, "spot_" + System.currentTimeMillis() + extension);
        try (InputStream input = getContentResolver().openInputStream(uri);
             FileOutputStream output = new FileOutputStream(destination)) {
            if (input == null) throw new Exception("선택한 파일을 읽을 수 없습니다.");
            byte[] buffer = new byte[8192];
            int length;
            while ((length = input.read(buffer)) != -1) output.write(buffer, 0, length);
        }
        return destination.getAbsolutePath();
    }

    private void saveSpot() {
        String place = placeInput.getText().toString().trim();
        String comment = commentInput.getText().toString().trim();
        if (selectedUri == null) {
            Toast.makeText(this, "사진 또는 동영상을 선택해 주세요.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!locationSelected) {
            placeInput.setError("지도에서 장소를 선택해 주세요.");
            return;
        }
        if (comment.length() > 150) {
            commentInput.setError("한마디는 150자 이내로 입력해 주세요.");
            return;
        }

        List<String> tags = new ArrayList<>();
        String rawTags = tagsInput.getText().toString().trim();
        if (!rawTags.isEmpty()) {
            for (String item : rawTags.split(",")) {
                String tag = item.trim().replace("|", "").replace("#", "");
                if (tag.isEmpty()) continue;
                if (tag.length() > 15) {
                    tagsInput.setError("태그는 각각 15자 이내로 입력해 주세요.");
                    return;
                }
                if (!tags.contains(tag)) tags.add(tag);
                if (tags.size() > 5) {
                    tagsInput.setError("태그는 최대 5개까지 입력할 수 있어요.");
                    return;
                }
            }
        }

        requestLocation(true);
    }
    private void persistSpot() {
        if(saving)return; saving=true;
        String place=placeInput.getText().toString(); String comment=commentInput.getText().toString().trim();
        List<String> tags=new ArrayList<>(); for(String item:tagsInput.getText().toString().split(",")){String tag=item.trim().replace("#", "").replace("|", "");if(!tag.isEmpty()&&!tags.contains(tag))tags.add(tag);}
        if(selectedUri==null || comment.length()>150 || tags.size()>5 || tags.stream().anyMatch(t->t.length()>15)){saving=false;Toast.makeText(this,"입력 내용을 확인해 주세요.",Toast.LENGTH_SHORT).show();return;}
        String mediaPath = null;
        try {
            mediaPath = copyMediaToInternalStorage(selectedUri);
            Spot spot = new Spot(0, "나", place, selectedLatitude, selectedLongitude,
                    System.currentTimeMillis(), mediaPath, selectedType, comment,
                    selectedMood, android.text.TextUtils.join("|", tags));
            long id = new SpotDatabase(this).addSpot(spot);
            if (id == -1) throw new Exception("데이터베이스 저장에 실패했습니다.");
            Toast.makeText(this, "스팟을 등록했어요.", Toast.LENGTH_SHORT).show();
            setResult(RESULT_OK);
            finish();
        } catch (Exception e) {
            saving=false;
            if (mediaPath != null) new File(mediaPath).delete();
            Toast.makeText(this, "스팟 등록 실패: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }
}
