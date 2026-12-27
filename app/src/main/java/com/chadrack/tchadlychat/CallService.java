package com.chadrack.tchadlychat;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
public class CallService extends Service{
public static final String CANAL="appel_en_cours";
public static final int NOTIF_ID=4242;
public static void demarrer(Context c,String nom,long debutMs){
Intent i=new Intent(c,CallService.class);
i.putExtra("nom",nom);
i.putExtra("debut",debutMs);
if(Build.VERSION.SDK_INT>=26)c.startForegroundService(i);
else c.startService(i);
}
public static void arreter(Context c){
c.stopService(new Intent(c,CallService.class));
}
@Override
public int onStartCommand(Intent intent,int flags,int startId){
String nom=intent!=null&&intent.getStringExtra("nom")!=null?intent.getStringExtra("nom"):"TchadlyChat";
NotificationManager nm=(NotificationManager)getSystemService(Context.NOTIFICATION_SERVICE);
if(Build.VERSION.SDK_INT>=26){
NotificationChannel canal=new NotificationChannel(CANAL,"Appel en cours",NotificationManager.IMPORTANCE_LOW);
nm.createNotificationChannel(canal);
}
Intent ouvrir=new Intent(this,CallActivity.class);
ouvrir.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP);
PendingIntent pi=PendingIntent.getActivity(this,0,ouvrir,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,CANAL):new Notification.Builder(this);
b.setContentTitle("Appel en cours avec "+nom)
.setContentText("Touche pour revenir à l'appel")
.setSmallIcon(android.R.drawable.sym_call_outgoing)
.setContentIntent(pi)
.setOngoing(true);
startForeground(NOTIF_ID,b.build());
return START_NOT_STICKY;
}
@Override
public IBinder onBind(Intent intent){return null;}
}
