package com.example.subject_competition_management_system.repository;

import com.example.subject_competition_management_system.entity.Friendship;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FriendshipRepository extends JpaRepository<Friendship, Long> {
    
    @Query("SELECT f FROM Friendship f WHERE (f.requester.uid = :userId OR f.addressee.uid = :userId) AND f.status = 'ACCEPTED'")
    List<Friendship> findFriendsByUserId(String userId);

    @Query("SELECT f FROM Friendship f WHERE " +
           "((f.requester.uid = :userId OR f.addressee.uid = :userId) AND f.status = 'ACCEPTED') " +
           "OR (f.requester.uid = :userId AND f.requesterTop = true) " +
           "OR (f.addressee.uid = :userId AND f.addresseeTop = true)")
    List<Friendship> findFriendsOrPinnedByUserId(String userId);

    @Query("SELECT f FROM Friendship f WHERE f.requester.uid = :userId AND f.addressee.uid = :friendId")
    Optional<Friendship> findByRequesterIdAndAddresseeId(String userId, String friendId);

    @Query("SELECT f FROM Friendship f WHERE (f.requester.uid = :userId AND f.addressee.uid = :friendId) OR (f.requester.uid = :friendId AND f.addressee.uid = :userId)")
    Optional<Friendship> findFriendshipBetween(String userId, String friendId);

    List<Friendship> findByAddresseeUidAndStatus(String addresseeId, String status);

    Optional<Friendship> findByRequesterUidAndAddresseeUidAndStatus(String requesterId, String addresseeId, String status);
}
