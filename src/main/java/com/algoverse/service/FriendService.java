package com.algoverse.service;

import com.algoverse.dsa.CustomArrayList;
import com.algoverse.dsa.CustomHashMap;
import com.algoverse.model.User;
import com.algoverse.store.GameStore;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Friend graph operations, request workflow, Trie-powered profile search,
 * and BFS distance-2 mutual-friend suggestions.
 */
public class FriendService {
    private final GameStore store;
    private final ProfileService profileService;

    public FriendService(GameStore store, ProfileService profileService) {
        this.store = store;
        this.profileService = profileService;
    }

    public Map<String, Object> listFriends(User viewer) {
        synchronized (store) {
            List<Object> friends = new ArrayList<>();
            CustomArrayList<String> nbrs = store.friendGraph.neighbors(viewer.id);
            for (int i = 0; i < nbrs.size(); i++) {
                User f = store.usersById.get(nbrs.get(i));
                if (f != null) friends.add(compactUserDto(f, "FRIEND"));
            }

            List<Object> incoming = new ArrayList<>();
            for (int i = 0; i < viewer.incomingRequests.size(); i++) {
                User u = store.usersById.get(viewer.incomingRequests.get(i));
                if (u != null) incoming.add(compactUserDto(u, "INCOMING"));
            }

            List<Object> outgoing = new ArrayList<>();
            for (int i = 0; i < viewer.outgoingRequests.size(); i++) {
                User u = store.usersById.get(viewer.outgoingRequests.get(i));
                if (u != null) outgoing.add(compactUserDto(u, "OUTGOING"));
            }

            // Distance-2 friend-of-friend suggestions via CustomGraph.bfsDistances
            List<Object> suggestions = new ArrayList<>();
            CustomHashMap<String, Integer> dists = store.friendGraph.bfsDistances(viewer.id);
            CustomArrayList<String> distKeys = dists.keys();
            for (int i = 0; i < distKeys.size(); i++) {
                String uid = distKeys.get(i);
                if (dists.get(uid) == 2
                        && !viewer.incomingRequests.contains(uid)
                        && !viewer.outgoingRequests.contains(uid)) {
                    User cand = store.usersById.get(uid);
                    if (cand != null) suggestions.add(compactUserDto(cand, "NONE"));
                }
            }

            Map<String, Object> res = new LinkedHashMap<>();
            res.put("friends", friends);
            res.put("incoming", incoming);
            res.put("outgoing", outgoing);
            res.put("suggestions", suggestions);
            return res;
        }
    }

    public Map<String, Object> sendRequest(User from, String targetQuery) {
        if (targetQuery == null || targetQuery.isBlank()) {
            throw new ServiceException(400, "INVALID_INPUT", "Enter a player's username or ID (e.g. AV-10001).");
        }
        synchronized (store) {
            User target = store.findByIdOrUsername(targetQuery);
            if (target == null) {
                throw new ServiceException(404, "USER_NOT_FOUND", "No player found matching '" + targetQuery.trim() + "'.");
            }
            if (target.id.equals(from.id)) {
                throw new ServiceException(400, "SELF_REQUEST", "You cannot send a friend request to yourself.");
            }
            if (store.friendGraph.hasEdge(from.id, target.id)) {
                throw new ServiceException(409, "ALREADY_FRIENDS", "You are already friends with " + target.username + ".");
            }
            if (from.outgoingRequests.contains(target.id)) {
                throw new ServiceException(409, "ALREADY_REQUESTED", "Friend request already sent to " + target.username + ".");
            }
            // If target already requested us, auto-accept!
            if (from.incomingRequests.contains(target.id)) {
                return respondRequest(from, target.id, true);
            }
            from.outgoingRequests.add(target.id);
            target.incomingRequests.add(from.id);
            from.pushActivity("Sent friend request to " + target.username);
            target.pushActivity("Received friend request from " + from.username);
            store.save();

            Map<String, Object> res = new LinkedHashMap<>();
            res.put("status", "OUTGOING");
            res.put("target", compactUserDto(target, "OUTGOING"));
            return res;
        }
    }

    public Map<String, Object> respondRequest(User user, String requesterId, boolean accept) {
        synchronized (store) {
            User requester = store.findByIdOrUsername(requesterId);
            if (requester == null || !user.incomingRequests.contains(requester.id)) {
                throw new ServiceException(404, "REQUEST_NOT_FOUND", "Friend request not found.");
            }
            user.incomingRequests.removeValue(requester.id);
            requester.outgoingRequests.removeValue(user.id);
            if (accept) {
                store.friendGraph.addEdge(user.id, requester.id);
                user.pushActivity("Became friends with " + requester.username);
                requester.pushActivity(user.username + " accepted your friend request");
            }
            store.save();
            return listFriends(user);
        }
    }

    public Map<String, Object> cancelRequest(User user, String targetId) {
        synchronized (store) {
            User target = store.findByIdOrUsername(targetId);
            if (target != null) {
                user.outgoingRequests.removeValue(target.id);
                target.incomingRequests.removeValue(user.id);
                store.save();
            }
            return listFriends(user);
        }
    }

    public Map<String, Object> removeFriend(User user, String friendId) {
        synchronized (store) {
            User friend = store.findByIdOrUsername(friendId);
            if (friend != null && store.friendGraph.hasEdge(user.id, friend.id)) {
                store.friendGraph.removeEdge(user.id, friend.id);
                user.pushActivity("Removed " + friend.username + " from friends");
                store.save();
            }
            return listFriends(user);
        }
    }

    public List<Map<String, Object>> searchProfiles(User viewer, String query) {
        synchronized (store) {
            List<Map<String, Object>> out = new ArrayList<>();
            CustomArrayList<String> ids;
            if (query == null || query.isBlank()) {
                ids = new CustomArrayList<>();
                CustomArrayList<User> all = store.usersById.values();
                for (int i = 0; i < all.size() && ids.size() < 20; i++) {
                    ids.add(all.get(i).id);
                }
            } else {
                ids = store.userTrie.searchPrefix(query, 20);
            }
            for (int i = 0; i < ids.size(); i++) {
                User target = store.usersById.get(ids.get(i));
                if (target == null) continue;
                String status = "NONE";
                if (viewer != null) {
                    if (viewer.id.equals(target.id)) status = "SELF";
                    else if (store.friendGraph.hasEdge(viewer.id, target.id)) status = "FRIEND";
                    else if (viewer.outgoingRequests.contains(target.id)) status = "OUTGOING";
                    else if (viewer.incomingRequests.contains(target.id)) status = "INCOMING";
                }
                out.add(compactUserDto(target, status));
            }
            return out;
        }
    }

    public Map<String, Object> getPublicProfile(User viewer, String idOrUsername) {
        synchronized (store) {
            User target = store.findByIdOrUsername(idOrUsername);
            if (target == null) {
                throw new ServiceException(404, "USER_NOT_FOUND", "Player not found.");
            }
            return profileService.toPublicDto(target, viewer);
        }
    }

    private Map<String, Object> compactUserDto(User u, String friendshipStatus) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", u.id);
        m.put("username", u.username);
        m.put("avatarId", u.avatarId);
        m.put("level", u.getLevel());
        m.put("rankTitle", u.getRankTitle());
        m.put("xp", u.xp);
        m.put("solvedCount", u.getSolvedCount());
        m.put("online", (System.currentTimeMillis() - u.lastSeenAt) < 120_000L);
        m.put("friendshipStatus", friendshipStatus);
        return m;
    }
}
