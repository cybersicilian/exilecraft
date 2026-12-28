// Launch from the app bundle even under Finder translocation or from a read-only disk.
#import <Cocoa/Cocoa.h>
#include <unistd.h>

int main(int argc, char *argv[]) {
    @autoreleasepool {
        NSString *root = NSBundle.mainBundle.resourcePath;
        NSString *java = [root stringByAppendingPathComponent:@"runtime/Contents/Home/bin/java"];
        NSString *jar = [root stringByAppendingPathComponent:@"Exilecraft.jar"];
        NSString *icon = [@"-Xdock:icon=" stringByAppendingString:
                          [root stringByAppendingPathComponent:@"Exilecraft.icns"]];
        const char **args = calloc(argc + 6, sizeof(char *));
        args[0] = java.fileSystemRepresentation;
        args[1] = "-Xdock:name=Exilecraft";
        args[2] = icon.UTF8String;
        args[3] = "-jar";
        args[4] = jar.fileSystemRepresentation;
        for (int i = 1; i < argc; i++) args[i+4] = argv[i];
        execv(args[0], (char *const *)args);
        NSAlert *alert = [NSAlert new];
        alert.messageText = @"Exilecraft couldn’t open";
        alert.informativeText = @"The bundled runtime is unavailable. Download a fresh copy of the app.";
        [alert runModal];
        return 1;
    }
}
