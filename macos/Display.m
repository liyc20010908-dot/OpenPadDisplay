#import <AppKit/AppKit.h>
@interface CGVirtualDisplayDescriptor : NSObject
@property unsigned int vendorID, productID, serialNum, maxPixelsWide, maxPixelsHigh;
@property CGSize sizeInMillimeters;
@property(copy) NSString *name;
@property(strong) dispatch_queue_t queue;
@end
@interface CGVirtualDisplayMode : NSObject
-(id)initWithWidth:(unsigned int)w height:(unsigned int)h refreshRate:(double)hz;
@end
@interface CGVirtualDisplaySettings : NSObject
@property unsigned int hiDPI;
@property(copy) NSArray *modes;
@end
@interface CGVirtualDisplay : NSObject
-(id)initWithDescriptor:(CGVirtualDisplayDescriptor*)d;
-(BOOL)applySettings:(CGVirtualDisplaySettings*)s;
@property(readonly) CGDirectDisplayID displayID;
@end
static CGVirtualDisplay *display;
int main(){@autoreleasepool{
 CGVirtualDisplayDescriptor *d=[CGVirtualDisplayDescriptor new];
 d.name=@"OpenPadDisplay";d.vendorID=1234;d.productID=18660;d.serialNum=18660;
 d.queue=dispatch_get_main_queue();d.sizeInMillimeters=CGSizeMake(230,144);
 d.maxPixelsWide=2560;d.maxPixelsHigh=1600;
 display=[[CGVirtualDisplay alloc]initWithDescriptor:d];
 CGVirtualDisplaySettings *s=[CGVirtualDisplaySettings new];
 s.hiDPI=1;s.modes=@[[[CGVirtualDisplayMode alloc]initWithWidth:1280 height:800 refreshRate:60]];
 if(![display applySettings:s])return 1;
 printf("%u\n",display.displayID);fflush(stdout);
 [[NSRunLoop currentRunLoop] run];
}}
