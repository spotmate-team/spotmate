package com.example.spotmate;

import android.content.Intent;
import android.net.Uri;
import android.media.MediaMetadataRetriever;
import android.widget.ImageView;
import android.widget.VideoView;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

// 메인 지도 화면: 저장된 스팟을 표시하고 검색/필터/상세 화면을 연결
public class MainActivity extends AppCompatActivity implements OnMapReadyCallback {
    private GoogleMap map;
    private final List<Spot> allSpots = new ArrayList<>();
    private Spot selectedSpot;
    private TextView cardTitle, cardSubtitle;
    private MaterialButton joinButton;
    private long selectedSpotId = -1;

    private Uri selectedUri;
    private String selectedType;
    private String selectedMood = "☺ 기분 좋음";
    private double selectedLatitude;
    private double selectedLongitude;
    private boolean locationSelected;
    private boolean saving;
    private boolean adding;

    private ImageView mediaPreview;
    private VideoView videoPreview;
    private View mediaPlaceholder;
    private TextView placeInput;
    private EditText commentInput, tagsInput;
    private TextView moodLabel;

    private final ActivityResultLauncher<String[]> mediaPicker = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri == null || !adding) return;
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

    private View addPanel;
    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        addPanel = findViewById(R.id.addPanel);
        initAddPanel();

        SupportMapFragment fragment = (SupportMapFragment) getSupportFragmentManager().findFragmentById(R.id.map);
        if (fragment != null) fragment.getMapAsync(this);

        cardTitle = findViewById(R.id.spotCardTitle);
        cardSubtitle = findViewById(R.id.spotCardSubtitle);
        joinButton = findViewById(R.id.joinButton);
        findViewById(R.id.placeCard).setOnClickListener(v -> openSelectedSpot());
        joinButton.setOnClickListener(v -> toggleGoReaction());

        // 하단 메뉴: 소셜은 등록된 스팟 목록, 홈은 지도, 추가는 등록 화면
        LinearLayout bottom = findViewById(R.id.bottomNavigation);
        bottom.getChildAt(0).setOnClickListener(v -> { closeAddPanel(); showSocialList(); });
        bottom.getChildAt(1).setOnClickListener(v -> {
            closeAddPanel();

            refreshSpots();
            Toast.makeText(this, "홈 지도로 이동했어요.", Toast.LENGTH_SHORT).show();
        });
        bottom.getChildAt(2).setOnClickListener(v -> openAddSpot());

        findViewById(R.id.currentLocationButton).setOnClickListener(v -> {
            locate();
        });
        findViewById(R.id.settingButton).setOnClickListener(v ->
                new AlertDialog.Builder(this).setTitle("설정")
                        .setMessage("SpotMate는 현재 기기 내부에 스팟을 저장합니다. 로그인이나 서버 연결은 사용하지 않습니다.")
                        .setPositiveButton("확인", null).show());
        findViewById(R.id.notificationButton).setOnClickListener(v ->
                Toast.makeText(this, "새 알림이 없어요.", Toast.LENGTH_SHORT).show());

        setupSearch();

    }

    @Override protected void onResume() {
        super.onResume();
        refreshSpots();
    }

    private final ActivityResultLauncher<String[]> locationPermission=registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result->{if(NearbyLocation.allowed(this))locate();});
    private void locate(){if(!NearbyLocation.allowed(this)){locationPermission.launch(new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION,android.Manifest.permission.ACCESS_COARSE_LOCATION});return;} NearbyLocation.get(this,l->{if(isFinishing()||isDestroyed()||map==null)return;if(l==null){Toast.makeText(this,"현재 위치를 확인할 수 없어요.",Toast.LENGTH_LONG).show();return;}try{map.setMyLocationEnabled(true);}catch(SecurityException ignored){}map.animateCamera(CameraUpdateFactory.newLatLngZoom(new LatLng(l.getLatitude(),l.getLongitude()),16f));});}
    private void setupSearch() {
        EditText search = findViewById(R.id.searchEditText);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { drawMarkers(); }
            @Override public void afterTextChanged(Editable s) { }
        });
    }

    private void openAddSpot() {
        if (pickingLocation) { finishPicking(false); return; }
        if (adding && !pickingLocation) { closeAddPanel(); return; }
        pickingLocation=false; adding=true; drawMarkers(); showAddPanel();
    }

    private void openSelectedSpot() {
        if (selectedSpot == null) {
            Toast.makeText(this, "상세히 볼 스팟을 먼저 선택해 주세요.", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(this, SpotDetailActivity.class);
        intent.putExtra("spot_id", selectedSpot.id);
        startActivity(intent);
    }

    private void toggleGoReaction() {
        if (selectedSpot == null) {
            Toast.makeText(this, "먼저 스팟을 등록하거나 지도에서 선택해 주세요.", Toast.LENGTH_SHORT).show();
            return;
        }
        boolean active = TemporarySpotStore.toggleReaction(selectedSpot.id, "GO");
        Toast.makeText(this, active ? "나도 갈래! 반응을 남겼어요." : "반응을 취소했어요.", Toast.LENGTH_SHORT).show();
        updateSelectedCard();
    }

    private void refreshSpots() {
        allSpots.clear();
        allSpots.addAll(TemporarySpotStore.active());
        drawMarkers();
    }

    // 검색창 입력값만으로 장소, 작성자, 코멘트, 태그를 검색한다.
    private boolean matches(Spot spot, String keyword) {
        String query = keyword.replace("#", "").trim();
        return query.isEmpty() || containsQuery(spot.placeName, query)
                || containsQuery(spot.authorName, query)
                || containsQuery(spot.comment, query)
                || containsQuery(spot.tags, query);
    }

    private boolean containsQuery(String value, String query) {
        return value != null && value.toLowerCase(Locale.KOREA).contains(query);
    }

    private void drawMarkers() {
        if (map == null || pickingLocation) return;
        map.clear();
        String keyword = ((EditText)findViewById(R.id.searchEditText)).getText().toString().trim().toLowerCase(Locale.KOREA);
        Spot first = null;
        for (Spot spot : allSpots) {
            if (!matches(spot, keyword)) continue;
            Marker marker = map.addMarker(new MarkerOptions()
                    .position(new LatLng(spot.latitude, spot.longitude))
                    .icon(com.google.android.gms.maps.model.BitmapDescriptorFactory.defaultMarker(spot.id % 3 == 0 ? 45f : spot.id % 3 == 1 ? 90f : 30f))
                    .title(spot.placeName)
                    .snippet(spot.authorName + " · " + remainingText(spot)));
            if (marker != null) {
                marker.setTag(spot.id);
                if (first == null) first = spot;
            }
        }
        selectedSpot = null;
        for (Spot spot : allSpots) {
            if (spot.id == selectedSpotId && matches(spot, keyword)) selectedSpot = spot;
        }
        if (selectedSpot == null) selectedSpot = first;
        selectedSpotId = selectedSpot != null ? selectedSpot.id : -1;
        updateSelectedCard();
    }

    private String remainingText(Spot spot) {
        long millis = spot.getRemainingMillis();
        long hours = millis / 3600000L;
        long minutes = (millis % 3600000L) / 60000L;
        return hours > 0 ? hours + "시간 " + minutes + "분 남음" : minutes + "분 남음";
    }

    private void updateSelectedCard() {
        findViewById(R.id.placeCard).setVisibility(adding ? View.GONE : View.VISIBLE);
        if (selectedSpot == null) {
            boolean searching = !((EditText)findViewById(R.id.searchEditText)).getText().toString().trim().isEmpty();
            cardTitle.setText(searching ? "검색 결과가 없어요" : "등록된 스팟이 없어요");
            cardSubtitle.setText(searching ? "다른 검색어를 입력해 보세요." : "하단 추가 버튼으로 첫 스팟을 등록해 보세요.");
            joinButton.setEnabled(false);
            joinButton.setText("나도 갈래!");
            return;
        }
        cardTitle.setText(selectedSpot.authorName + " · " + selectedSpot.placeName);
        cardSubtitle.setText(remainingText(selectedSpot) + " · 눌러서 상세 보기");
        joinButton.setEnabled(true);
        joinButton.setText(TemporarySpotStore.hasReaction(selectedSpot.id, "GO") ? "✓ 갈래 취소" : "나도 갈래!");
    }

    private void showSocialList() {
        List<Spot> spots = TemporarySpotStore.active();
        if (spots.isEmpty()) {
            new AlertDialog.Builder(this).setTitle("소셜")
                    .setMessage("아직 올라온 스팟이 없어요. 첫 스팟을 올려보세요.")
                    .setPositiveButton("확인", null).show();
            return;
        }
        String[] items = new String[spots.size()];
        for (int i = 0; i < spots.size(); i++) {
            Spot spot = spots.get(i);
            items[i] = spot.placeName + " · " + spot.authorName + " · " + remainingText(spot);
        }
        new AlertDialog.Builder(this).setTitle("주변 스팟")
                .setItems(items, (dialog, which) -> {
                    Intent intent = new Intent(this, SpotDetailActivity.class);
                    intent.putExtra("spot_id", spots.get(which).id);
                    startActivity(intent);
                }).setNegativeButton("닫기", null).show();
    }

    @Override public void onMapReady(GoogleMap googleMap) {
        map = googleMap;
        map.setOnMapClickListener(this::choosePoint);
        map.setOnMarkerClickListener(marker -> {
            if (pickingLocation) { choosePoint(marker.getPosition()); return true; }
            Object tag = marker.getTag();
            if (tag instanceof Long) {
                selectedSpotId = (Long) tag;
                for (Spot spot : allSpots) if (spot.id == selectedSpotId) selectedSpot = spot;
                updateSelectedCard();
                openSelectedSpot();
            }
            return true;
        });
        refreshSpots();
        locate();
    }
    private void initAddPanel() {
        mediaPreview = findViewById(R.id.mediaPreview);
        videoPreview = findViewById(R.id.videoPreview);
        mediaPlaceholder = findViewById(R.id.mediaPlaceholder);
        placeInput = findViewById(R.id.placeNameInput);
        commentInput = findViewById(R.id.commentInput);
        tagsInput = findViewById(R.id.tagsInput);
        moodLabel = findViewById(R.id.moodLabel);

        findViewById(R.id.backButton).setOnClickListener(v -> closeAddPanel());
        findViewById(R.id.mediaPickButton).setOnClickListener(v -> showMediaPicker());
        findViewById(R.id.saveSpotButton).setOnClickListener(v -> saveSpot());

        findViewById(R.id.pickLocation).setOnClickListener(v -> requestLocation(false));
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

    private void showAddPanel() {
        findViewById(R.id.placeCard).setVisibility(View.GONE);
        findViewById(R.id.currentLocationButton).setVisibility(View.GONE);
        addPanel.animate().cancel();
        addPanel.setVisibility(View.VISIBLE);
        addPanel.post(() -> { if (!adding || pickingLocation) return; addPanel.setTranslationY(addPanel.getHeight()); addPanel.animate().translationY(0).setDuration(260).start(); });
        if ("VIDEO".equals(selectedType) && selectedUri != null) videoPreview.start();
        updateNav(true);
    }
    private void closeAddPanel() {
        if (!adding) return;
        adding=false; pickingLocation=false;
        hidePicker();
        findViewById(R.id.placeCard).setVisibility(View.VISIBLE);
        findViewById(R.id.currentLocationButton).setVisibility(View.VISIBLE);
        videoPreview.pause();
        addPanel.animate().cancel();
        addPanel.animate().translationY(addPanel.getHeight()).setDuration(220).withEndAction(() -> { if (!adding) addPanel.setVisibility(View.GONE); }).start();
        updateNav(false); drawMarkers();
    }
    private void updateNav(boolean add) {
        LinearLayout nav=findViewById(R.id.bottomNavigation);
        nav.getChildAt(1).setBackgroundResource(add?android.R.color.transparent:R.drawable.bg_nav_selected);
        nav.getChildAt(2).setBackgroundResource(add?R.drawable.bg_nav_selected:android.R.color.transparent);
        ((TextView)nav.getChildAt(1)).setTextColor(add?0xFF666666:0xFF456B16);
        ((TextView)nav.getChildAt(2)).setTextColor(add?0xFF456B16:0xFF666666);
    }
    @Override public void onBackPressed() {
        if (pickingLocation) { finishPicking(false); }
        else if (adding) closeAddPanel(); else super.onBackPressed();
    }
    private void showMediaPicker() {
        mediaPicker.launch(new String[]{"image/*", "video/*"});

    }

    private final ActivityResultLauncher<String[]> permission = registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> { if(NearbyLocation.allowed(this)) requestLocation(false); else Toast.makeText(this,"위치 권한이 필요해요.",Toast.LENGTH_LONG).show(); });
    private void requestLocation(boolean save) {
        if(!NearbyLocation.allowed(this)){permission.launch(new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION,android.Manifest.permission.ACCESS_COARSE_LOCATION});return;}
        Toast.makeText(this,"현재 위치 확인 중…",Toast.LENGTH_SHORT).show();
        NearbyLocation.get(this, location -> {if(isFinishing() || isDestroyed() || !adding)return; if(location==null){Toast.makeText(this,"현재 위치를 확인할 수 없어요. 위치 설정을 확인해 주세요.",Toast.LENGTH_LONG).show();return;} if(save){if(!NearbyLocation.within(location,selectedLatitude,selectedLongitude)){Toast.makeText(this,"현재 위치에서 5km 이내만 등록할 수 있어요.",Toast.LENGTH_LONG).show();return;} persistSpot();}else showMapPicker(location);});
    }
    // 지도에서 선택한 실제 좌표를 저장하며 허용 범위를 원으로 표시
    private boolean pickingLocation;
    private android.location.Location pickOrigin;
    private LatLng pendingPoint;
    private Marker pendingMarker;
    private View pickerHeader, pickerFooter;
    private TextView pickerStatus;
    private android.widget.Button pickerConfirm;

    // 선택 화면에 들어갈 때만 안내 UI를 생성한다. 초기 화면은 변경하지 않는다.
    private void showMapPicker(android.location.Location location) {
        if (map == null || !adding || pickingLocation) return;
        pickingLocation = true;
        pickOrigin = location;
        pendingPoint = null;
        pendingMarker = null;
        addPanel.animate().cancel();
        addPanel.setVisibility(View.GONE);
        videoPreview.pause();
        findViewById(R.id.topBar).setVisibility(View.GONE);
        android.widget.FrameLayout root = (android.widget.FrameLayout) findViewById(android.R.id.content).findViewById(R.id.map).getParent();
        TextView header = new TextView(this);
        header.setText("장소 선택\n지도에서 원하는 위치를 터치하세요 (5km 이내)");
        header.setTextColor(0xFF45670D);
        header.setGravity(android.view.Gravity.CENTER);
        header.setPadding(dp(12), dp(12), dp(12), dp(12));
        header.setBackgroundResource(R.drawable.bg_sheet);
        android.widget.FrameLayout.LayoutParams hp = new android.widget.FrameLayout.LayoutParams(-1,-2,android.view.Gravity.TOP);
        hp.setMargins(dp(12),dp(36),dp(12),0);
        root.addView(header,hp); pickerHeader=header;
        LinearLayout footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.VERTICAL);
        footer.setPadding(dp(12),dp(8),dp(12),dp(8));
        footer.setBackgroundResource(R.drawable.bg_sheet);
        pickerStatus = new TextView(this);
        pickerStatus.setText("아직 선택한 장소가 없어요.");
        pickerStatus.setTextColor(0xFF333333);
        pickerStatus.setGravity(android.view.Gravity.CENTER);
        footer.addView(pickerStatus);
        LinearLayout buttons = new LinearLayout(this);
        android.widget.Button cancel = new android.widget.Button(this);
        cancel.setText("취소"); cancel.setOnClickListener(v -> finishPicking(false));
        pickerConfirm = new android.widget.Button(this);
        pickerConfirm.setText("이 위치로 선택"); pickerConfirm.setEnabled(false);
        pickerConfirm.setOnClickListener(v -> finishPicking(true));
        buttons.addView(cancel,new LinearLayout.LayoutParams(0,dp(48),1));
        buttons.addView(pickerConfirm,new LinearLayout.LayoutParams(0,dp(48),2));
        footer.addView(buttons);
        android.widget.FrameLayout.LayoutParams fp = new android.widget.FrameLayout.LayoutParams(-1,-2,android.view.Gravity.BOTTOM);
        fp.setMargins(dp(12),0,dp(12),dp(76));
        root.addView(footer,fp); pickerFooter=footer;
        map.clear();
        // 기존 카메라와 지도 타일을 유지한다. 범위 원은 그리지 않는다.
    }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private void choosePoint(LatLng point) {
        if (!pickingLocation) return;
        if (!NearbyLocation.within(pickOrigin, point.latitude, point.longitude)) {
            Toast.makeText(this,"현재 위치에서 5km 이내만 선택할 수 있어요.",Toast.LENGTH_LONG).show();
            return;
        }
        pendingPoint=point;
        if (pendingMarker != null) pendingMarker.remove();
        pendingMarker=map.addMarker(new MarkerOptions().position(point).title("선택한 위치"));
        pickerStatus.setText(String.format(Locale.KOREA,"선택 위치 %.5f, %.5f",point.latitude,point.longitude));
        pickerConfirm.setEnabled(true);
    }
    private void hidePicker() {
        if (pickerHeader != null) ((android.view.ViewGroup)pickerHeader.getParent()).removeView(pickerHeader);
        if (pickerFooter != null) ((android.view.ViewGroup)pickerFooter.getParent()).removeView(pickerFooter);
        pickerHeader=null; pickerFooter=null; pendingPoint=null; pendingMarker=null;
        findViewById(R.id.topBar).setVisibility(View.VISIBLE);
    }
    private void finishPicking(boolean confirm) {
        if (!pickingLocation || (confirm && pendingPoint == null)) return;
        if (confirm) {
            selectedLatitude=pendingPoint.latitude; selectedLongitude=pendingPoint.longitude;
            locationSelected=true;
            placeInput.setText(String.format(Locale.KOREA,"선택 위치 %.5f, %.5f",selectedLatitude,selectedLongitude));
            placeInput.setError(null);
        }
        pickingLocation=false; hidePicker(); drawMarkers(); showAddPanel();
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
        File directory = new File(getCacheDir(), "spot_test_media");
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
            long id = TemporarySpotStore.add(spot);
            selectedSpotId = id;
            Toast.makeText(this, "스팟을 등록했어요.", Toast.LENGTH_SHORT).show();
            saving=false; selectedUri=null; locationSelected=false; placeInput.setText("선택된 장소 없음"); commentInput.setText(""); tagsInput.setText(""); videoPreview.stopPlayback(); videoPreview.setVisibility(View.GONE); mediaPreview.setVisibility(View.GONE); mediaPlaceholder.setVisibility(View.VISIBLE); closeAddPanel(); ((EditText)findViewById(R.id.searchEditText)).setText(""); refreshSpots();
        } catch (Exception e) {
            saving=false;
            if (mediaPath != null) new File(mediaPath).delete();
            Toast.makeText(this, "스팟 등록 실패: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }
}
