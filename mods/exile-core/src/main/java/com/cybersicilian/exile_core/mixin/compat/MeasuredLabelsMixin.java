package com.cybersicilian.exile_core.mixin.compat;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** Only client screens that bypass translations for their labels.
 * CompatMixinPlugin checks the formatter or concatenation recipe before adapting a label. */
@Pseudo
@Mixin(targets = {
        "com.crist.celestech.cliente.anexo.PantallasAnexo",
        "com.crist.celestech.cliente.generador.MonitorGenerador",
        "com.crist.celestech.cliente.mejoras.MejorasScreen",
        "com.crist.celestech.cliente.plataforma.MonitorPlataforma",
        "com.crist.celestech.integracion.create.cliente.TransductorCineticoRenderer",
        "blusunrize.immersiveengineering.client.ClientEventHandler",
        "blusunrize.immersiveengineering.client.gui.info.EnergyInfoArea",
        "com.atsuishio.superbwarfare.client.tooltip.ClientCellImageTooltip",
        "com.atsuishio.superbwarfare.client.tooltip.ClientChargingStationImageTooltip",
        "com.atsuishio.superbwarfare.client.tooltip.ClientGunImageTooltip",
        "com.brandon3055.draconicevolution.client.gui.GeneratorGui",
        "com.brandon3055.draconicevolution.client.gui.ReactorGui",
        "com.brandon3055.draconicevolution.integration.jei.FusionRecipeCategory",
        "com.crist.celestech.cliente.astillero.AstilleroScreen",
        "com.crist.celestech.cliente.canon.AppCanonProd",
        "com.crist.celestech.cliente.cargador.CargadorScreen",
        "com.crist.celestech.cliente.comun.CeldaEnergia",
        "com.crist.celestech.cliente.fabricador.FabricadorScreen",
        "com.crist.celestech.cliente.generador.GeneradorScreen",
        "com.crist.celestech.cliente.guia.wiki.AppWiki",
        "com.crist.celestech.cliente.mesa.MesaImplantesScreen",
        "com.crist.celestech.cliente.os.EscritorioOs",
        "com.crist.celestech.cliente.os.apps.AppBancoProd",
        "com.crist.celestech.cliente.os.apps.AppBombaProd",
        "com.crist.celestech.cliente.os.apps.AppCentrifugadoraProd",
        "com.crist.celestech.cliente.os.apps.AppCriogenizadorProd",
        "com.crist.celestech.cliente.os.apps.AppElectrolizadorProd",
        "com.crist.celestech.cliente.os.apps.AppGeneradorProd",
        "com.crist.celestech.cliente.os.apps.AppPanelSolarProd",
        "com.crist.celestech.cliente.os.apps.AppTermoelectricoProd",
        "com.crist.celestech.cliente.os.apps.EstacionProduccionOs",
        "com.crist.celestech.cliente.procesado.KitFino",
        "com.crist.celestech.cliente.solar.PanelSolarScreen",
        "com.crist.celestech.cliente.termoelectrico.GeneradorTermoScreen",
        "com.crist.celestech.cliente.visor.HudVisor",
        "com.crist.celestech.cliente.visor.VisorScreen",
        "com.crist.celestech.integracion.PanelRecetaMaquina",
        "com.crist.celestech.integracion.create.cliente.TransductorCineticoScreen"
}, remap = false)
abstract class MeasuredLabelsMixin {}
