package com.example.smartjalan;

import android.os.Bundle;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;

public class DocumentActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Ensure this layout file name matches the one in step 3
        setContentView(R.layout.activity_document);

        // Get the title and URL passed from ProfileFragment
        String title = getIntent().getStringExtra("DOCUMENT_TITLE");
        String url = getIntent().getStringExtra("DOCUMENT_URL");

        // 1. Set the ActionBar/Toolbar title
        ActionBar actionBar = getSupportActionBar();
        if (actionBar != null) {
            actionBar.setTitle(title);
            actionBar.setDisplayHomeAsUpEnabled(true); // Enable back button
        }

        // 2. Load the content into the WebView
        WebView webView = findViewById(R.id.webViewDocument);

        if (url != null && !url.isEmpty()) {
            // This setting is optional but improves security and handling of links
            webView.setWebViewClient(new WebViewClient());

            // This setting is required if your document uses JavaScript (not likely for static policy)
            // webView.getSettings().setJavaScriptEnabled(true);

            webView.loadUrl(url);
        } else {
            Toast.makeText(this, "Document content not found.", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    // Handle the back button press on the ActionBar
    @Override
    public boolean onSupportNavigateUp() {
        onBackPressed();
        return true;
    }
}