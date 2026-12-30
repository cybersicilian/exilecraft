package trial;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.*;
import net.neoforged.neoforge.items.wrapper.RangedWrapper;
import static trial.Radiochemistry.*;

record Ports(FluidTank first,FluidTank second) implements IFluidHandler {
    FluidTank tank(int i){
        if(i<0||i>=getTanks())throw new IndexOutOfBoundsException(i);
        return i==0?first:second;
    }
    FluidTank with(FluidStack stack){return second!=null&&second.isFluidValid(stack)?second:first;}
    public int getTanks(){return second==null?1:2;}
    public FluidStack getFluidInTank(int i){return tank(i).getFluid();}
    public int getTankCapacity(int i){return tank(i).getCapacity();}
    public boolean isFluidValid(int i,FluidStack stack){return tank(i).isFluidValid(stack);}
    public int fill(FluidStack s,FluidAction action){return with(s).fill(s,action);}
    public FluidStack drain(FluidStack s,FluidAction action){return with(s).drain(s,action);}
    public FluidStack drain(int amount,FluidAction action){return (first.isEmpty()&&second!=null?second:first).drain(amount,action);}
    static Direction front(Cell cell){return cell.getBlockState().getValue(Machine.FACE);}
    static boolean side(Cell cell,Direction d){return d==front(cell).getClockWise()||d==front(cell).getCounterClockWise();}
    static boolean energy(Cell cell,Direction d){return d==null||d==(cell.processor()?front(cell).getOpposite():Direction.DOWN);}
    static boolean liquid(Cell cell,Direction d){
        return d==null||(cell.processor()?d==Direction.UP:cell.scrubber()?side(cell,d):d!=Direction.DOWN);
    }
    static IItemHandler inventory(Cell c,Direction d){
        if(c.scrubber())return null;
        if(d==null)return c.slots;
        boolean in=c.processor()?d==front(c).getClockWise():d==Direction.UP;
        boolean out=c.processor()?d==front(c).getCounterClockWise()||d==Direction.DOWN:side(c,d);
        if(!in&&!out)return null;
        return new RangedWrapper(c.slots,in?0:1,in?1:2){
            public net.minecraft.world.item.ItemStack extractItem(int slot,int amount,boolean simulate){
                return in?net.minecraft.world.item.ItemStack.EMPTY:super.extractItem(slot,amount,simulate);
            }
        };
    }
}
