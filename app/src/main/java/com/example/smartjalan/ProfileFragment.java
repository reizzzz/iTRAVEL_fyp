package com.example.smartjalan;

import android.app.ProgressDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserInfo;
import com.google.firebase.auth.GoogleAuthProvider;

public class ProfileFragment extends Fragment {

    private FirebaseAuth mAuth;
    private ProgressDialog progressDialog;

    private ImageView btnBack;
    private LinearLayout btnChangePassword, btnDeleteAccount, btnPrivacy, btnTerms;

    public ProfileFragment() {
        // Required empty public constructor
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_profile, container, false);

        mAuth = FirebaseAuth.getInstance();

        // Initialize UI elements
        btnBack = view.findViewById(R.id.btnBack);
        btnChangePassword = view.findViewById(R.id.btnChangePassword);
        btnDeleteAccount = view.findViewById(R.id.btnDeleteAccount);
        btnPrivacy = view.findViewById(R.id.btnPrivacy);
        btnTerms = view.findViewById(R.id.btnTerms);

        // Setup Progress Dialog
        progressDialog = new ProgressDialog(getContext());
        progressDialog.setMessage("Please wait...");
        progressDialog.setCancelable(false);

        // Set Listeners
        btnBack.setOnClickListener(v -> requireActivity().getSupportFragmentManager().popBackStack());
        btnChangePassword.setOnClickListener(v -> checkProviderAndShowPasswordDialog());
        btnDeleteAccount.setOnClickListener(v -> showDeleteAccountConfirmationBottomSheet());

        // ⭐ UPDATED: Functional Policy and Terms Listeners ⭐
        // We will load the files from the 'assets' folder using file:///android_asset/
        btnPrivacy.setOnClickListener(v -> openDocument("Privacy Policy", "file:///android_asset/privacy_policy.html"));
        btnTerms.setOnClickListener(v -> openDocument("Terms and Conditions", "file:///android_asset/terms_and_conditions.html"));

        return view;
    }

    // --- 📄 NEW METHOD: Open Document ---
    /**
     * Launches the DocumentActivity to display the specified document from assets.
     * @param title The title for the new activity (e.g., "Privacy Policy").
     * @param url The local file path in assets (file:///android_asset/...).
     */
    private void openDocument(String title, String url) {
        if (getActivity() == null) return;

        // Ensure you have created DocumentActivity as shown in the next step
        Intent intent = new Intent(getActivity(), DocumentActivity.class);
        intent.putExtra("DOCUMENT_TITLE", title);
        intent.putExtra("DOCUMENT_URL", url);
        startActivity(intent);
    }
    // --- END NEW METHOD ---


    // --- Helper to check if user signed in with email/password (Unchanged) ---
    private void checkProviderAndShowPasswordDialog() {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user == null) {
            Toast.makeText(getContext(), "You need to be logged in to change password.", Toast.LENGTH_SHORT).show();
            return;
        }

        // Check if the user's current provider includes email/password
        boolean isEmailPasswordUser = false;
        for (UserInfo provider : user.getProviderData()) {
            if (provider.getProviderId().equals(EmailAuthProvider.PROVIDER_ID)) {
                isEmailPasswordUser = true;
                break;
            }
        }

        if (isEmailPasswordUser) {
            showReauthForPasswordChangeBottomSheet(user);
        } else {
            Toast.makeText(getContext(), "Password change is only available for email/password accounts.", Toast.LENGTH_LONG).show();
        }
    }


    // --- 🔑 Change Password Bottom Sheet Flow (Unchanged) ---

    private void showReauthForPasswordChangeBottomSheet(FirebaseUser user) {
        final BottomSheetDialog bottomSheetDialog = new BottomSheetDialog(requireContext());
        View view = LayoutInflater.from(getContext()).inflate(R.layout.dialog_input, null);
        bottomSheetDialog.setContentView(view);

        TextView title = view.findViewById(R.id.tvDialogTitle);
        EditText input = view.findViewById(R.id.etDialogInput);
        Button btnPositive = view.findViewById(R.id.btnPositive);
        Button btnNegative = view.findViewById(R.id.btnNegative);

        title.setText("Verify Current Password");
        input.setHint("Current Password");
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        btnPositive.setText("Verify");

        btnPositive.setOnClickListener(v -> {
            String currentPassword = input.getText().toString().trim();
            if (currentPassword.isEmpty()) {
                Toast.makeText(getContext(), "Current password required.", Toast.LENGTH_SHORT).show();
                return;
            }
            bottomSheetDialog.dismiss();
            reauthenticateUser(user, currentPassword);
        });

        btnNegative.setOnClickListener(v -> bottomSheetDialog.dismiss());
        bottomSheetDialog.show();
    }

    private void reauthenticateUser(FirebaseUser user, String currentPassword) {
        progressDialog.show();
        AuthCredential credential = EmailAuthProvider.getCredential(user.getEmail(), currentPassword);

        user.reauthenticate(credential)
                .addOnCompleteListener(task -> {
                    progressDialog.dismiss();
                    if (task.isSuccessful()) {
                        showNewPasswordBottomSheet(user);
                    } else {
                        Toast.makeText(getContext(), "Verification failed. Incorrect password.", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void showNewPasswordBottomSheet(FirebaseUser user) {
        final BottomSheetDialog bottomSheetDialog = new BottomSheetDialog(requireContext());
        View view = LayoutInflater.from(getContext()).inflate(R.layout.dialog_input, null);
        bottomSheetDialog.setContentView(view);

        TextView title = view.findViewById(R.id.tvDialogTitle);
        EditText input = view.findViewById(R.id.etDialogInput);
        Button btnPositive = view.findViewById(R.id.btnPositive);
        Button btnNegative = view.findViewById(R.id.btnNegative);

        title.setText("Enter New Password");
        input.setHint("New Password (min 6 characters)");
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        btnPositive.setText("Change");

        btnPositive.setOnClickListener(v -> {
            String newPassword = input.getText().toString().trim();
            if (newPassword.length() < 6) {
                Toast.makeText(getContext(), "Password must be at least 6 characters.", Toast.LENGTH_SHORT).show();
                return;
            }
            bottomSheetDialog.dismiss();
            updatePassword(user, newPassword);
        });

        btnNegative.setOnClickListener(v -> bottomSheetDialog.dismiss());
        bottomSheetDialog.show();
    }

    private void updatePassword(FirebaseUser user, String newPassword) {
        progressDialog.show();
        user.updatePassword(newPassword)
                .addOnCompleteListener(task -> {
                    progressDialog.dismiss();
                    if (task.isSuccessful()) {
                        Toast.makeText(getContext(), "Password updated successfully!", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(getContext(), "Failed to update password. Please try again.", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    // --- ❌ DELETE ACCOUNT FLOW MODIFIED TO HANDLE PROVIDERS ❌ ---

    private void showDeleteAccountConfirmationBottomSheet() {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user == null) {
            Toast.makeText(getContext(), "You need to be logged in to delete your account.", Toast.LENGTH_SHORT).show();
            return;
        }

        final BottomSheetDialog bottomSheetDialog = new BottomSheetDialog(requireContext());
        View view = LayoutInflater.from(getContext()).inflate(R.layout.dialog_confirmation, null);
        bottomSheetDialog.setContentView(view);

        TextView title = view.findViewById(R.id.tvDialogTitle);
        TextView message = view.findViewById(R.id.tvDialogMessage);
        Button btnPositive = view.findViewById(R.id.btnPositive);
        Button btnNegative = view.findViewById(R.id.btnNegative);

        title.setText("Delete Account");
        message.setText("Are you sure you want to delete your account? This action is irreversible. You will be prompted to verify your identity."); // Updated message
        btnPositive.setText("Delete");
        btnPositive.setBackgroundColor(requireContext().getResources().getColor(android.R.color.holo_red_dark));

        btnPositive.setOnClickListener(v -> {
            bottomSheetDialog.dismiss();
            showReauthFlowForProvider(user); // <-- New centralized check
        });

        btnNegative.setOnClickListener(v -> bottomSheetDialog.dismiss());
        bottomSheetDialog.show();
    }

    private void showReauthFlowForProvider(FirebaseUser user) {
        String primaryProviderId = "";

        // Find the actual provider that isn't the internal 'firebase' provider
        for (UserInfo info : user.getProviderData()) {
            String providerId = info.getProviderId();
            if (providerId != null && !providerId.equals("firebase")) {
                primaryProviderId = providerId;
                break;
            }
        }

        // If we couldn't find a specific provider (e.g., truly anonymous)
        if (primaryProviderId.isEmpty()) {
            primaryProviderId = user.getProviderId(); // Fallback to the user's top-level provider ID
        }

        if (primaryProviderId.equals(EmailAuthProvider.PROVIDER_ID)) {
            // 1. Email/Password User: Use password dialog
            showReauthenticateAndDeleteBottomSheet(user);
        } else if (primaryProviderId.equals(GoogleAuthProvider.PROVIDER_ID)) {
            // 2. Google User: Must trigger Google Sign-In re-authentication

            // Ensure you replace MainActivity with your actual Activity class
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).startGoogleReauthForDeletion();
            } else {
                Toast.makeText(getContext(), "Google Re-auth setup incomplete in Activity.", Toast.LENGTH_LONG).show();
            }

        } else if (primaryProviderId.equals("anonymous")) { // Handle Anonymous users
            // 3. Anonymous User: No re-auth needed, delete directly.
            deleteUserAccount(user);
        } else {
            // 4. Other Providers (Phone, Facebook, etc.)
            Toast.makeText(getContext(), "Secure deletion for " + primaryProviderId + " is not yet supported.", Toast.LENGTH_LONG).show();
        }
    }

    // --- Email/Password Re-authentication Dialog ---
    private void showReauthenticateAndDeleteBottomSheet(FirebaseUser user) {
        final BottomSheetDialog bottomSheetDialog = new BottomSheetDialog(requireContext());
        View view = LayoutInflater.from(getContext()).inflate(R.layout.dialog_input, null);
        bottomSheetDialog.setContentView(view);

        TextView title = view.findViewById(R.id.tvDialogTitle);
        EditText input = view.findViewById(R.id.etDialogInput);
        Button btnPositive = view.findViewById(R.id.btnPositive);
        Button btnNegative = view.findViewById(R.id.btnNegative);

        title.setText("Confirm Deletion");
        input.setHint("Enter Current Password");
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        btnPositive.setText("Confirm Delete");
        btnPositive.setBackgroundColor(requireContext().getResources().getColor(android.R.color.holo_red_dark));

        btnPositive.setOnClickListener(v -> {
            String currentPassword = input.getText().toString().trim();
            if (currentPassword.isEmpty()) {
                Toast.makeText(getContext(), "Password required for confirmation.", Toast.LENGTH_SHORT).show();
                return;
            }
            bottomSheetDialog.dismiss();
            reauthenticateAndDeleteAccount(user, currentPassword);
        });

        btnNegative.setOnClickListener(v -> bottomSheetDialog.dismiss());
        bottomSheetDialog.show();
    }

    // --- Email/Password Re-authentication and Delete Execution ---
    private void reauthenticateAndDeleteAccount(FirebaseUser user, String currentPassword) {
        progressDialog.show();

        AuthCredential credential = EmailAuthProvider.getCredential(user.getEmail(), currentPassword);

        user.reauthenticate(credential)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        deleteUserAccount(user);
                    } else {
                        progressDialog.dismiss();
                        Toast.makeText(getContext(), "Re-authentication failed. Incorrect password.", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    // --- Google Re-authentication Handler ---
    /**
     * This method must be called by the hosting Activity/Fragment after a successful
     * Google Sign-In re-authentication result is received.
     * @param credential The AuthCredential returned by the successful Google Sign-In.
     */
    public void handleGoogleReauthSuccess(AuthCredential credential) {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user != null) {
            progressDialog.show();
            // Re-authenticate with the Google credential
            user.reauthenticate(credential)
                    .addOnCompleteListener(task -> {
                        if (task.isSuccessful()) {
                            deleteUserAccount(user); // Proceed to delete
                        } else {
                            progressDialog.dismiss();
                            Toast.makeText(getContext(), "Google re-authentication failed.", Toast.LENGTH_SHORT).show();
                        }
                    });
        }
    }

    // --- Final Deletion Execution (Robust Handling) ---
    private void deleteUserAccount(FirebaseUser user) {
        progressDialog.show();

        user.delete()
                .addOnSuccessListener(aVoid -> {
                    progressDialog.dismiss();
                    // ONLY execute success logic here
                    Toast.makeText(getContext(), "Account deleted successfully.", Toast.LENGTH_SHORT).show();

                    // Navigate to Login/Registration screen after successful deletion
                    Intent intent = new Intent(getActivity(), LoginActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    if (getActivity() != null) getActivity().finish();
                })
                .addOnFailureListener(e -> {
                    progressDialog.dismiss();

                    // Log the detailed error message
                    String errorMessage = "Account deletion failed. Error: " + e.getMessage();
                    Toast.makeText(getContext(), errorMessage, Toast.LENGTH_LONG).show();

                    // IMPORTANT: Force the current user token to refresh/reload.
                    user.reload();
                    // Do NOT navigate away. The user is still logged in.
                });
    }
}