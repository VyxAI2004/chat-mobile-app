package vn.edu.course.chat.ui.chat;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.Collections;
import java.util.List;

import vn.edu.course.chat.ChatApp;
import vn.edu.course.chat.data.remote.dto.ConversationMemberDto;
import vn.edu.course.chat.data.remote.dto.MessageDto;
import vn.edu.course.chat.data.remote.dto.UserDto;
import vn.edu.course.chat.data.repository.ConversationRepository;

public class ChatInfoViewModel extends AndroidViewModel {
    private final ConversationRepository conversationRepository;
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<List<MessageDto>> messages =
            new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<Throwable> error = new MutableLiveData<>();
    private final MutableLiveData<Boolean> searchExpanded = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> membersLoading = new MutableLiveData<>(false);
    private final MutableLiveData<List<ConversationMemberDto>> members =
            new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<String> currentUserId = new MutableLiveData<>();
    private final MutableLiveData<Throwable> memberActionError = new MutableLiveData<>();
    private final MutableLiveData<Integer> memberActionSuccessRes = new MutableLiveData<>();
    private String searchQuery = "";
    private boolean requestStarted;
    private boolean membersRequestStarted;

    public ChatInfoViewModel(@NonNull Application application) {
        super(application);
        conversationRepository = ((ChatApp) application).getConversationRepository();
    }

    public LiveData<Boolean> getLoading() {
        return loading;
    }

    public LiveData<List<MessageDto>> getMessages() {
        return messages;
    }

    public LiveData<Throwable> getError() {
        return error;
    }

    public LiveData<Boolean> getSearchExpanded() {
        return searchExpanded;
    }

    public LiveData<Boolean> getMembersLoading() {
        return membersLoading;
    }

    public LiveData<List<ConversationMemberDto>> getMembers() {
        return members;
    }

    public LiveData<String> getCurrentUserId() {
        return currentUserId;
    }

    public LiveData<Throwable> getMemberActionError() {
        return memberActionError;
    }

    public LiveData<Integer> getMemberActionSuccessRes() {
        return memberActionSuccessRes;
    }

    public void consumeMemberActionError() {
        memberActionError.setValue(null);
    }

    public void consumeMemberActionSuccess() {
        memberActionSuccessRes.setValue(null);
    }

    public String getSearchQuery() {
        return searchQuery;
    }

    public void setSearchQuery(String query) {
        searchQuery = query == null ? "" : query;
    }

    public void setSearchExpanded(boolean expanded) {
        searchExpanded.setValue(expanded);
    }

    public void loadMessagesIfNeeded(String conversationId) {
        if (!requestStarted) {
            loadMessages(conversationId);
        }
    }

    public void loadMessages(String conversationId) {
        if (conversationId == null || conversationId.trim().isEmpty()) {
            return;
        }
        requestStarted = true;
        loading.setValue(true);
        error.setValue(null);
        conversationRepository.getMessages(
                conversationId,
                new ConversationRepository.MessagesCallback() {
                    @Override
                    public void onSuccess(List<MessageDto> result) {
                        loading.postValue(false);
                        messages.postValue(result);
                    }

                    @Override
                    public void onError(Throwable requestError) {
                        loading.postValue(false);
                        error.postValue(requestError);
                    }
                }
        );
    }

    public void loadMembersIfNeeded(String conversationId) {
        if (!membersRequestStarted) {
            loadMembers(conversationId);
        }
    }

    public void loadMembers(String conversationId) {
        if (conversationId == null || conversationId.trim().isEmpty()) {
            return;
        }
        membersRequestStarted = true;
        membersLoading.setValue(true);
        if (currentUserId.getValue() == null) {
            conversationRepository.getCurrentUser(new ConversationRepository.UserCallback() {
                @Override
                public void onSuccess(UserDto user) {
                    currentUserId.postValue(user.id);
                }

                @Override
                public void onError(Throwable ignored) {
                }
            });
        }
        conversationRepository.getConversationMembers(
                conversationId,
                new ConversationRepository.MembersCallback() {
                    @Override
                    public void onSuccess(List<ConversationMemberDto> result) {
                        membersLoading.postValue(false);
                        members.postValue(result);
                    }

                    @Override
                    public void onError(Throwable requestError) {
                        membersLoading.postValue(false);
                        memberActionError.postValue(requestError);
                    }
                }
        );
    }

    public void addMember(String conversationId, String userId, int successMessageRes) {
        if (conversationId == null || userId == null) {
            return;
        }
        membersLoading.setValue(true);
        conversationRepository.addConversationMembers(
                conversationId,
                Collections.singletonList(userId),
                new ConversationRepository.MembersCallback() {
                    @Override
                    public void onSuccess(List<ConversationMemberDto> result) {
                        membersLoading.postValue(false);
                        members.postValue(result);
                        memberActionSuccessRes.postValue(successMessageRes);
                    }

                    @Override
                    public void onError(Throwable requestError) {
                        membersLoading.postValue(false);
                        memberActionError.postValue(requestError);
                    }
                }
        );
    }

    public void removeMember(String conversationId, String userId, int successMessageRes) {
        if (conversationId == null || userId == null) {
            return;
        }
        membersLoading.setValue(true);
        conversationRepository.removeConversationMember(
                conversationId,
                userId,
                new ConversationRepository.ActionCallback() {
                    @Override
                    public void onSuccess() {
                        memberActionSuccessRes.postValue(successMessageRes);
                        loadMembers(conversationId);
                    }

                    @Override
                    public void onError(Throwable requestError) {
                        membersLoading.postValue(false);
                        memberActionError.postValue(requestError);
                    }
                }
        );
    }

    public void searchUsers(String phonePrefix, ConversationRepository.UserSearchCallback callback) {
        conversationRepository.searchUsers(phonePrefix, callback);
    }
}
