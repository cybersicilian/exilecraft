import com.minenash.seamless_loading_screen.OnLeaveHelper;
import com.minenash.seamless_loading_screen.ScreenshotLoader;
import com.minenash.seamless_loading_screen.config.SeamlessLoadingScreenConfig;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;

/** Observe exit ownership without a real world, network, user screenshots or background threads. */
public final class CheckLeave {
    private static NativeImage image;
    private static Runnable pending;
    private static boolean reject,finished;

    public static NativeImage takeScreenshot(RenderTarget target) {
        return image=Screenshot.takeScreenshot(target);
    }

    public static ExecutorService ioPool() {
        return new ThreadPoolExecutor(0,1,1,TimeUnit.SECONDS,new LinkedBlockingQueue<>()) {
            @Override public void execute(Runnable task) {
                if (reject) throw new RejectedExecutionException();
                assert pending==null;
                pending=task;
            }
        };
    }

    private static boolean open() throws Exception {
        var field=NativeImage.class.getDeclaredField("pixels");
        field.setAccessible(true);
        return field.getLong(image)!=0;
    }

    static void verify(boolean optimized) throws Exception {
        // The offline transform ran in a separate JVM. Regenerate its in-memory
        // shared-local implementation in this VM before calling takeScreenShot.
        OfflineMixin.start();
        com.llamalad7.mixinextras.service.MixinExtrasService.getFrom(
                com.llamalad7.mixinextras.utils.Blackboard.get("MixinExtrasServiceInstance")).initialize();
        com.llamalad7.mixinextras.sugar.impl.ref.LocalRefClassGenerator.getForType(
                org.objectweb.asm.Type.getType(Object.class));
        var field=ScreenshotLoader.class.getDeclaredField("fileName");
        field.setAccessible(true);
        var options=SeamlessLoadingScreenConfig.get();
        for (String mode:new String[]{"remote","local","disabled","nofolder","rejected","callback"}) {
            Minecraft.getInstance().local=!mode.equals("remote") && !mode.equals("nofolder");
            options.updateWorldIcon=!mode.equals("disabled") && !mode.equals("callback");
            Path file=mode.equals("nofolder") ? Path.of("skip.png") : Path.of("test-world",mode+".png");
            field.set(null,file.toString());
            reject=mode.equals("rejected");
            finished=false;
            pending=null;
            OnLeaveHelper.onceFinished=() -> {
                finished=true;
                if (mode.equals("callback")) throw new IllegalStateException("fixture");
            };
            try {
                OnLeaveHelper.takeScreenShot();
                assert !reject && !mode.equals("callback");
            } catch (RejectedExecutionException e) {
                assert reject;
            } catch (IllegalStateException e) {
                assert mode.equals("callback") && "fixture".equals(e.getMessage());
            }
            assert finished!=reject;
            assert Files.isRegularFile(file)!=mode.equals("nofolder");
            if (mode.equals("local")) {
                assert pending!=null && open();
                pending.run();
                assert !open();
                try(var icon=NativeImage.read(Files.newInputStream(Path.of("world-icon.png")))) {
                    assert icon.getWidth()==64 && icon.getHeight()==64;
                }
            } else {
                assert pending==null && open()!=optimized : mode;
                if (!optimized) image.close();
            }
        }
        System.out.println("PASS exit capture ownership, deferred icon, rejection, callback and missing-folder guard");
    }
}
