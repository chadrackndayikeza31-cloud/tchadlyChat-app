package com.chadrack.tchadlychat;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.messaging.FirebaseMessaging;
import java.util.HashMap;
import java.util.Map;
public class TokenFCM{
public static void enregistrer(){
FirebaseUser u=FirebaseAuth.getInstance().getCurrentUser();
if(u==null)return;
final String uid=u.getUid();
FirebaseMessaging.getInstance().getToken().addOnSuccessListener(t->{
if(t==null||t.trim().isEmpty())return;
Map<String,Object> m=new HashMap<>();
m.put("fcmToken",t);
FirebaseFirestore.getInstance().collection("users").document(uid).set(m,SetOptions.merge());
});
}
}
