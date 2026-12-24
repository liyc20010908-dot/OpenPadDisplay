#import <Foundation/Foundation.h>
#import <IOBluetooth/IOBluetooth.h>
#import <arpa/inet.h>
#import <netinet/tcp.h>
#import <unistd.h>
#import <signal.h>
@interface Bridge:NSObject<IOBluetoothRFCOMMChannelDelegate>
@property(strong) IOBluetoothRFCOMMChannel *active;
@property int fd;
@end
@implementation Bridge
-(void)incoming:(IOBluetoothUserNotification*)n channel:(IOBluetoothRFCOMMChannel*)c {
 if(self.active){[c closeChannel];return;}
 int s=socket(AF_INET,SOCK_STREAM,0);
 struct sockaddr_in addr={.sin_len=sizeof(addr),.sin_family=AF_INET,.sin_port=htons(18664),.sin_addr.s_addr=htonl(INADDR_LOOPBACK)};
 if(s<0||connect(s,(struct sockaddr*)&addr,sizeof(addr))){if(s>=0)close(s);[c closeChannel];return;}
 int flag=1;setsockopt(s,IPPROTO_TCP,TCP_NODELAY,&flag,sizeof(flag));
 self.fd=s;self.active=c;
 [c setDelegate:self];
 fprintf(stderr,"RFCOMM open MTU=%d\n",[c getMTU]);
 dispatch_async(dispatch_get_global_queue(QOS_CLASS_USER_INTERACTIVE,0),^{
  @autoreleasepool {
   unsigned char buf[4096];ssize_t count;
   while((count=recv(s,buf,MIN(sizeof(buf),[c getMTU]),0))>0){
    if([c writeSync:buf length:(UInt16)count]!=kIOReturnSuccess)break;
   }
   dispatch_async(dispatch_get_main_queue(),^{
    if(self.active==c){self.active=nil;[c setDelegate:nil];[c closeChannel];}
    close(s);
   });
  }
 });
}
-(void)rfcommChannelData:(IOBluetoothRFCOMMChannel*)c data:(void*)p length:(size_t)len {
 if(c!=self.active)return;
 while(len){ssize_t n=send(self.fd,p,len,MSG_DONTWAIT);if(n<=0){shutdown(self.fd,SHUT_RDWR);return;}p+=n;len-=n;}
}
-(void)rfcommChannelClosed:(IOBluetoothRFCOMMChannel*)c {
 if(c==self.active){shutdown(self.fd,SHUT_RDWR);self.active=nil;fprintf(stderr,"RFCOMM closed\n");}
}
@end
int main(){@autoreleasepool{
 signal(SIGPIPE,SIG_IGN);
 uuid_t uuid;
 [[[NSUUID alloc]initWithUUIDString:@"31076f25-187e-4d00-b70e-c281d45db1f0"] getUUIDBytes:uuid];
 // Avoid immediate reuse of a channel cached by the remote Bluetooth stack.
 NSString *state=@"radio-channel";
 NSInteger prev=[[NSString stringWithContentsOfFile:state encoding:NSUTF8StringEncoding error:nil] integerValue];
 NSInteger preferred=(prev>=8 && prev<15)?prev+1:8;
 NSDictionary *service=@{@"0001":@[[NSData dataWithBytes:uuid length:16]],@"0004":@[@[[IOBluetoothSDPUUID uuid16:0x0100]],@[[IOBluetoothSDPUUID uuid16:3],@{@"DataElementType":@1,@"DataElementSize":@1,@"DataElementValue":@(preferred)}]],@"0005":@[[IOBluetoothSDPUUID uuid16:0x1002]],@"0100":@"OpenPadDisplay 6"};
 IOBluetoothSDPServiceRecord *r=[IOBluetoothSDPServiceRecord publishedServiceRecordWithDictionary:service];
 BluetoothRFCOMMChannelID channel=0;
 if(!r||[r getRFCOMMChannelID:&channel]||!channel){fprintf(stderr,"No RFCOMM registration\n");return 1;}
 [@(channel).stringValue writeToFile:state atomically:YES encoding:NSUTF8StringEncoding error:nil];
 Bridge *b=[Bridge new];
 id note=[IOBluetoothRFCOMMChannel registerForChannelOpenNotifications:b selector:@selector(incoming:channel:) withChannelID:channel direction:kIOBluetoothUserNotificationChannelDirectionIncoming];
 if(!note)return 2;
 signal(SIGTERM,SIG_IGN);
 dispatch_source_t stop=dispatch_source_create(DISPATCH_SOURCE_TYPE_SIGNAL,SIGTERM,0,dispatch_get_main_queue());
 dispatch_source_set_event_handler(stop,^{
  [note unregister];[r removeServiceRecord];[b.active closeChannel];exit(0);
 });
 dispatch_resume(stop);
 fprintf(stderr,"Bluetooth listening %d\n",channel);
 [[NSRunLoop mainRunLoop] run];
 dispatch_source_cancel(stop);
 [note unregister];[r removeServiceRecord];[b description];
}}
