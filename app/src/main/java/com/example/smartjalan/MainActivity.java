package com.example.smartjalan;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.MenuItem;
import android.widget.Toast;

import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.tasks.Task;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.firebase.auth.FirebaseAuth;

public class MainActivity extends AppCompatActivity {

    private static final String TAG = "MainActivity";
    private static final int RC_SIGN_IN_DELETE = 9002; // Unique request code for delete re-auth
    private static final String PROFILE_FRAGMENT_TAG = "ProfileFragmentTag"; // Tag for finding ProfileFragment

    private BottomNavigationView bottomNavigationView;
    private GoogleSignInClient mGoogleSignInClient;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // 1. Setup Google Sign-In Client
        // Ensure you use the Web Client ID for requestIdToken
        GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(getString(R.string.default_web_client_id)) // CRITICAL: Replace with your actual web client ID resource
                .requestEmail()
                .build();
        mGoogleSignInClient = GoogleSignIn.getClient(this, gso);

        bottomNavigationView = findViewById(R.id.bottom_navigation);

        // Load DiscoverFragment as the default screen
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.nav_host_fragment, new DiscoverFragment())
                .commit();

        // Handle navigation bar item clicks
        bottomNavigationView.setOnItemSelectedListener(new BottomNavigationView.OnItemSelectedListener() {
            @Override
            public boolean onNavigationItemSelected(@NonNull MenuItem item) {
                Fragment selected = null;
                String tag = null;

                int id = item.getItemId();
                if (id == R.id.menu_discover) {
                    selected = new DiscoverFragment();
                } else if (id == R.id.menu_notification) {
                    selected = new NotificationFragment();
                } else if (id == R.id.menu_my_items) {
                    selected = new MyItemsFragment();
                } else if (id == R.id.menu_settings) {
                    selected = new SettingsFragment();
                }

                if (selected != null) {
                    // Only use the tag if we know it's a fragment we need to find later (like ProfileFragment)
                    // If ProfileFragment is nested inside SettingsFragment, you MUST use the correct tag
                    // when navigating to the SettingsFragment's container, or rely on finding the
                    // current top-level fragment.
                    if (selected instanceof ProfileFragment) {
                        tag = PROFILE_FRAGMENT_TAG;
                    }

                    getSupportFragmentManager().beginTransaction()
                            .replace(R.id.nav_host_fragment, selected, tag) // Pass the tag when replacing
                            .commit();
                }

                return true;
            }
        });
    }

    // 2. REQUIRED METHOD: Starts the Google Sign-In flow for re-authentication
    /**
     * Called by ProfileFragment to initiate the Google Sign-In prompt for re-authentication
     * before deleting the account.
     */
    public void startGoogleReauthForDeletion() {
        Intent signInIntent = mGoogleSignInClient.getSignInIntent();
        startActivityForResult(signInIntent, RC_SIGN_IN_DELETE);
    }

    // 3. Handle the result of the Google Sign-In flow
    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == RC_SIGN_IN_DELETE) {
            if (resultCode == RESULT_OK) {
                Task<GoogleSignInAccount> task = GoogleSignIn.getSignedInAccountFromIntent(data);
                try {
                    GoogleSignInAccount account = task.getResult(ApiException.class);

                    // Get the ID token and build the AuthCredential
                    AuthCredential credential = GoogleAuthProvider.getCredential(account.getIdToken(), null);

                    // --- START: ROBUST FRAGMENT RETRIEVAL FIX ---
                    ProfileFragment profileFragment = null;

                    // 1. Check if ProfileFragment is the current top-level fragment
                    Fragment currentFragment = getSupportFragmentManager().findFragmentById(R.id.nav_host_fragment);

                    if (currentFragment instanceof ProfileFragment) {
                        profileFragment = (ProfileFragment) currentFragment;
                    }
                    // 2. If it's not the top-level, check if it was placed using the tag
                    else {
                        profileFragment = (ProfileFragment) getSupportFragmentManager().findFragmentByTag(PROFILE_FRAGMENT_TAG);

                        // 3. If ProfileFragment is nested (e.g., inside SettingsFragment),
                        //    we would need to search its child fragments here.
                        //    Example (if currentFragment is SettingsFragment):
                        /*
                        if (currentFragment instanceof SettingsFragment) {
                            profileFragment = (ProfileFragment) currentFragment.getChildFragmentManager().findFragmentByTag("YourNestedProfileTag");
                        }
                        */
                    }

                    // Final check and execution:
                    if (profileFragment != null && profileFragment.isAdded()) {
                        // Pass the credential back to the fragment to complete deletion
                        profileFragment.handleGoogleReauthSuccess(credential);
                    } else {
                        Log.e(TAG, "ProfileFragment not found, not attached, or user navigated away.");
                        // The user navigated away, we can't complete the secure operation.
                        Toast.makeText(this, "Verification failed. Please return to the profile screen and try again.", Toast.LENGTH_LONG).show();
                    }
                    // --- END: ROBUST FRAGMENT RETRIEVAL FIX ---

                } catch (ApiException e) {
                    // Google Sign In failed, typically a user cancellation or network error.
                    Log.w(TAG, "Google sign in failed for deletion: " + e.getStatusCode(), e);
                    Toast.makeText(this, "Google verification failed. Please try again.", Toast.LENGTH_LONG).show();
                }
            } else {
                Toast.makeText(this, "Google verification cancelled.", Toast.LENGTH_SHORT).show();
            }
        } else {
            // Must call super.onActivityResult for fragments to receive results
            super.onActivityResult(requestCode, resultCode, data);
        }
    }
}