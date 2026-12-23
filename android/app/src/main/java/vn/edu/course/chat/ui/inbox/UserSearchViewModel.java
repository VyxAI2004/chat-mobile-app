package vn.edu.course.chat.ui.inbox;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import vn.edu.course.chat.ChatApp;
import vn.edu.course.chat.data.remote.dto.ConversationListItemDto;
import vn.edu.course.chat.data.remote.dto.ConversationPeerDto;
import vn.edu.course.chat.data.remote.dto.ConversationResponseDto;
import vn.edu.course.chat.data.remote.dto.UserDto;
import vn.edu.course.chat.data.repository.ConversationRepository;

public class UserSearchViewModel extends AndroidViewModel {
    private final ConversationRepository conversationRepository;
    private final MutableLiveData<Boolean> groupMode = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> searching = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> loadingRecentUsers = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> creatingConversation = new MutableLiveData<>(false);
    private final MutableLiveData<List<UserDto>> users = new MutableLiveData<>();
    private final MutableLiveData<List<UserDto>> recentUsers =
            new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<List<UserDto>> selectedUsers =
            new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<Throwable> searchError = new MutableLiveData<>();
    private final MutableLiveData<Throwable> recentUsersError = new MutableLiveData<>();
    private final MutableLiveData<Throwable> createError = new MutableLiveData<>();
    private final MutableLiveData<OpenConversation> openConversation = new MutableLiveData<>();
    private final Map<String, UserDto> selectedUsersById = new LinkedHashMap<>();
    private long searchRequestGeneration;
    private boolean recentUsersLoaded;

    public UserSearchViewModel(@NonNull Application application) {
        super(application);
        conversationRepository = ((ChatApp) application).getConversationRepository();
    }

    public LiveData<Boolean> getSearching() {
        return searching;
    }

    public LiveData<Boolean> getGroupMode() {
        return groupMode;
    }

    public LiveData<Boolean> getLoadingRecentUsers() {
        return loadingRecentUsers;
    }

    public LiveData<Boolean> getCreatingConversation() {
        return creatingConversation;
    }

    public LiveData<List<UserDto>> getUsers() {
        return users;
    }

    public LiveData<List<UserDto>> getRecentUsers() {
        return recentUsers;
    }

    public LiveData<List<UserDto>> getSelectedUsers() {
        return selectedUsers;
    }

    public LiveData<Throwable> getSearchError() {
        return searchError;
    }

    public LiveData<Throwable> getRecentUsersError() {
        return recentUsersError;
    }

    public LiveData<Throwable> getCreateError() {
        return createError;
    }

    public LiveData<OpenConversation> getOpenConversation() {
        return openConversation;
    }

    public void searchUsers(String phonePrefix) {
        long requestGeneration = ++searchRequestGeneration;
        searching.setValue(true);
        searchError.setValue(null);
        users.setValue(null);

        conversationRepository.searchUsers(
                phonePrefix,
                new ConversationRepository.UserSearchCallback() {
                    @Override
                    public void onSuccess(List<UserDto> result) {
                        if (requestGeneration != searchRequestGeneration) {
                            return;
                        }
                        searching.postValue(false);
                        users.postValue(result);
                    }

                    @Override
                    public void onError(Throwable error) {
                        if (requestGeneration != searchRequestGeneration) {
                            return;
                        }
                        searching.postValue(false);
                        searchError.postValue(error);
                    }
                }
        );
    }

    public void enterGroupMode() {
        groupMode.setValue(true);
        createError.setValue(null);
        clearSearchResults();
        selectedUsersById.clear();
        publishSelectedUsers();
        loadRecentUsers();
    }

    public void exitGroupMode() {
        groupMode.setValue(false);
        createError.setValue(null);
        selectedUsersById.clear();
        publishSelectedUsers();
        clearSearchResults();
    }

    public void showRecentUsers() {
        clearSearchResults();
    }

    public void loadRecentUsersIfNeeded() {
        if (!recentUsersLoaded && !Boolean.TRUE.equals(loadingRecentUsers.getValue())) {
            loadRecentUsers();
        }
    }

    public void toggleSelectedUser(UserDto user) {
        if (user == null || user.id == null || user.id.trim().isEmpty()) {
            return;
        }
        if (selectedUsersById.containsKey(user.id)) {
            selectedUsersById.remove(user.id);
        } else {
            selectedUsersById.put(user.id, user);
        }
        publishSelectedUsers();
    }

    public void openDirectConversation(UserDto user) {
        if (Boolean.TRUE.equals(creatingConversation.getValue())) {
            return;
        }
        creatingConversation.setValue(true);
        createError.setValue(null);

        conversationRepository.createDirectConversation(
                user.id,
                new ConversationRepository.ConversationCallback() {
                    @Override
                    public void onSuccess(ConversationResponseDto conversation) {
                        creatingConversation.postValue(false);
                        openConversation.postValue(
                                new OpenConversation(
                                        conversation.id,
                                        user.displayName,
                                        "DIRECT",
                                        user.id,
                                        user.phone,
                                        user.avatarUrl
                                )
                        );
                    }

                    @Override
                    public void onError(Throwable error) {
                        creatingConversation.postValue(false);
                        createError.postValue(error);
                    }
                }
        );
    }

    public void createGroup(String title) {
        if (Boolean.TRUE.equals(creatingConversation.getValue())
                || selectedUsersById.isEmpty()) {
            return;
        }
        creatingConversation.setValue(true);
        createError.setValue(null);

        conversationRepository.createGroupConversation(
                title,
                new ArrayList<>(selectedUsersById.keySet()),
                new ConversationRepository.ConversationCallback() {
                    @Override
                    public void onSuccess(ConversationResponseDto conversation) {
                        creatingConversation.postValue(false);
                        String conversationTitle = conversation.title;
                        if (conversationTitle == null || conversationTitle.trim().isEmpty()) {
                            conversationTitle = title;
                        }
                        openConversation.postValue(
                                new OpenConversation(
                                        conversation.id,
                                        conversationTitle,
                                        "GROUP",
                                        null,
                                        null,
                                        null
                                )
                        );
                    }

                    @Override
                    public void onError(Throwable error) {
                        creatingConversation.postValue(false);
                        createError.postValue(error);
                    }
                }
        );
    }

    public void consumeOpenConversation() {
        openConversation.setValue(null);
    }

    private void loadRecentUsers() {
        loadingRecentUsers.setValue(true);
        recentUsersError.setValue(null);
        conversationRepository.getConversations(
                new ConversationRepository.ConversationsCallback() {
                    @Override
                    public void onSuccess(List<ConversationListItemDto> conversations) {
                        Map<String, UserDto> usersById = new LinkedHashMap<>();
                        for (ConversationListItemDto conversation : conversations) {
                            if (!"DIRECT".equals(conversation.type)
                                    || conversation.peerUser == null
                                    || conversation.peerUser.id == null
                                    || conversation.peerUser.id.trim().isEmpty()) {
                                continue;
                            }
                            UserDto user = toUser(conversation.peerUser);
                            if (!usersById.containsKey(user.id)) {
                                usersById.put(user.id, user);
                            }
                        }
                        recentUsersLoaded = true;
                        loadingRecentUsers.postValue(false);
                        recentUsers.postValue(new ArrayList<>(usersById.values()));
                    }

                    @Override
                    public void onError(Throwable error) {
                        loadingRecentUsers.postValue(false);
                        recentUsersError.postValue(error);
                    }
                }
        );
    }

    private UserDto toUser(ConversationPeerDto peer) {
        UserDto user = new UserDto();
        user.id = peer.id;
        user.phone = peer.phone;
        user.displayName = peer.displayName;
        user.avatarUrl = peer.avatarUrl;
        return user;
    }

    private void clearSearchResults() {
        searchRequestGeneration++;
        searching.setValue(false);
        users.setValue(null);
        searchError.setValue(null);
    }

    private void publishSelectedUsers() {
        selectedUsers.setValue(new ArrayList<>(selectedUsersById.values()));
    }

    public static final class OpenConversation {
        public final String conversationId;
        public final String title;
        public final String type;
        public final String peerUserId;
        public final String peerPhone;
        public final String peerAvatarUrl;

        OpenConversation(
                String conversationId,
                String title,
                String type,
                String peerUserId,
                String peerPhone,
                String peerAvatarUrl
        ) {
            this.conversationId = conversationId;
            this.title = title;
            this.type = type;
            this.peerUserId = peerUserId;
            this.peerPhone = peerPhone;
            this.peerAvatarUrl = peerAvatarUrl;
        }
    }
}
