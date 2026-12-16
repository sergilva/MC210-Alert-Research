package org.mc210alert.poc;
import android.app.*;
import android.service.notification.*;
import android.os.*;
import android.util.Log;
import java.time.ZoneId;
import java.util.Locale;
public final class MercusysNotificationListener extends NotificationListenerService {
 private static final String TAG="MC210AlertPoC",MERCUSYS_PACKAGE="com.mercusys.halo",CHANNEL_ID="mc210_original_event";
 private MercusysMediaImporter mediaImporter;
 @Override public void onListenerConnected(){super.onListenerConnected();mediaImporter=new MercusysMediaImporter(this);mediaImporter.start();}
 @Override public void onListenerDisconnected(){if(mediaImporter!=null){mediaImporter.stop();mediaImporter=null;}super.onListenerDisconnected();}
 @Override public void onNotificationPosted(StatusBarNotification sbn){
  if(sbn==null||!MERCUSYS_PACKAGE.equals(sbn.getPackageName()))return;
  Notification source=sbn.getNotification();if(source==null||source.extras==null)return;
  Bundle extras=source.extras;
  CharSequence tv=extras.getCharSequence(Notification.EXTRA_TITLE),bv=extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
  if(bv==null)bv=extras.getCharSequence(Notification.EXTRA_TEXT);
  String title=tv==null?"":tv.toString().trim(),body=bv==null?"":bv.toString().trim();
  if(title.isEmpty()||body.isEmpty())return;
  String normalized=(title+" "+body).toLowerCase(Locale.ROOT);
  final int type;
  if(normalized.contains("pessoa"))type=MercusysEventStore.TYPE_PERSON;
  else if(normalized.contains("movimento"))type=MercusysEventStore.TYPE_MOTION;
  else return;
  long posted=sbn.getPostTime();
  long parsed=MercusysEventTimestamp.parseEpochSeconds(body,posted,ZoneId.systemDefault());
  long eventSeconds=parsed>0?parsed:posted/1000L;
  if(parsed>0){
   MercusysEventStore.Result result=MercusysEventStore.record(this,parsed,type);
   if(result==MercusysEventStore.Result.DUPLICATE){Log.i(TAG,"Evento repetido ignorado; timestamp já registado.");return;}
   Log.i(TAG,result==MercusysEventStore.Result.UPGRADED_EVENT?"Evento movimento/pessoa correlacionado.":"Novo evento registado para correlação temporal.");
  }else Log.w(TAG,"Hora do evento não reconhecida; correlação temporal indisponível.");
  boolean person=type==MercusysEventStore.TYPE_PERSON||(parsed>0&&MercusysEventStore.hasPersonEvent(this,parsed));
  String label=person?"Pessoa detetada":"Movimento detetado";
  PendingIntent action=source.contentIntent;
  if(action==null)Log.w(TAG,"Notificação MERCUSYS sem contentIntent.");
  else Log.i(TAG,"Ação original disponível para reutilização.");
  postMirroredNotification(label,body,eventSeconds*1000L,eventSeconds,action);
  if(action!=null){
   MercusysDownloadAutomation.launchPlaybackIfEnabled(this,action,eventSeconds);
  }
 }
 private void postMirroredNotification(String label,String body,long eventMillis,long eventSeconds,PendingIntent action){
  NotificationManager manager=getSystemService(NotificationManager.class);if(manager==null){Log.e(TAG,"NotificationManager indisponível.");return;}
  if(Build.VERSION.SDK_INT>=26){NotificationChannel ch=new NotificationChannel(CHANNEL_ID,"Eventos da MC210",NotificationManager.IMPORTANCE_HIGH);ch.setDescription("Avisos da MC210 com a ação original da notificação MERCUSYS.");manager.createNotificationChannel(ch);}
  if(!manager.areNotificationsEnabled()){Log.w(TAG,"Notificações da MC210 Alert desactivadas.");return;}
  Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,CHANNEL_ID):new Notification.Builder(this);
  b.setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("MC210 Alert — "+label).setContentText(body)
   .setStyle(new Notification.BigTextStyle().bigText(body)).setWhen(eventMillis).setShowWhen(true)
   .setAutoCancel(true).setOnlyAlertOnce(true).setCategory(Notification.CATEGORY_EVENT).setPriority(Notification.PRIORITY_HIGH);
  if(action!=null)b.setContentIntent(action);else b.setContentText(body+" (a notificação original não disponibilizou uma acção clicável)");
  manager.notify((int)(eventSeconds&0x7fffffff),b.build());
  Log.i(TAG,"Aviso MC210 Alert apresentado; acção original="+(action!=null));
 }
}