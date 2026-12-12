package com.example.spotmate;

import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;

import java.io.File;

// 선택한 스팟의 상세 정보와 반응을 표시
public class SpotDetailActivity extends AppCompatActivity {
    private Spot spot;
    private MaterialButton goButton, pokeButton, curiousButton;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_spot_detail);
        long spotId = getIntent().getLongExtra("spot_id", -1L);
        spot = TemporarySpotStore.getSpot(spotId);
        if (spot == null || spot.getRemainingMillis() <= 0) {
            Toast.makeText(this, "만료되었거나 삭제된 스팟이에요.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        ((TextView)findViewById(R.id.detailAuthor)).setText(spot.authorName);
        ((TextView)findViewById(R.id.detailPlace)).setText(spot.placeName);
        ((TextView)findViewById(R.id.detailComment)).setText(spot.comment == null ? "" : spot.comment);
        ((TextView)findViewById(R.id.detailMoodTags)).setText((spot.mood == null ? "" : spot.mood) +
                (spot.tags == null || spot.tags.isEmpty() ? "" : "   #" + spot.tags.replace("|", "   #")));
        ((TextView)findViewById(R.id.detailTime)).setText(remainingText());
        ((TextView)findViewById(R.id.expiryNotice)).setText("이 스팟은 등록 후 6시간이 지나면 자동으로 만료돼요.");

        File media = new File(spot.mediaPath);
        if (media.exists() && "VIDEO".equals(spot.mediaType)) {
            VideoView video = findViewById(R.id.detailVideo);
            video.setVisibility(View.VISIBLE);
            video.setVideoPath(media.getAbsolutePath());
            video.setOnPreparedListener(mp -> { mp.setLooping(true); video.start(); });
        } else if (media.exists()) {
            ImageView image = findViewById(R.id.detailImage);
            image.setVisibility(View.VISIBLE);
            image.setImageURI(android.net.Uri.fromFile(media));
        }

        findViewById(R.id.detailBack).setOnClickListener(v -> finish());
        goButton = findViewById(R.id.goReaction);
        pokeButton = findViewById(R.id.pokeReaction);
        curiousButton = findViewById(R.id.curiousReaction);
        goButton.setOnClickListener(v -> toggle("GO", goButton, "나도 갈래!"));
        pokeButton.setOnClickListener(v -> toggle("POKE", pokeButton, "찌르기"));
        curiousButton.setOnClickListener(v -> toggle("CURIOUS", curiousButton, "여기 궁금해"));
        updateReactionButtons();
    }

    private String remainingText() {
        long millis = spot.getRemainingMillis();
        long hours = millis / 3600000L;
        long minutes = (millis % 3600000L) / 60000L;
        return hours > 0 ? hours + "시간 " + minutes + "분 남음" : minutes + "분 남음";
    }

    private void toggle(String type, MaterialButton button, String label) {
        boolean active = TemporarySpotStore.toggleReaction(spot.id, type);
        Toast.makeText(this, active ? label + " 반응을 남겼어요." : "반응을 취소했어요.", Toast.LENGTH_SHORT).show();
        updateReactionButtons();
    }

    private void updateReactionButtons() {
        goButton.setText(TemporarySpotStore.hasReaction(spot.id, "GO") ? "✓ 갈래 취소" : "♟ 나도 갈래!");
        pokeButton.setText(TemporarySpotStore.hasReaction(spot.id, "POKE") ? "✓ 찌르기 취소" : "♧ 찌르기");
        curiousButton.setText(TemporarySpotStore.hasReaction(spot.id, "CURIOUS") ? "✓ 궁금해 취소" : "ⓘ 여기 궁금해");
    }
}
