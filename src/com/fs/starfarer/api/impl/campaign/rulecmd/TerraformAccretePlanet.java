package com.fs.starfarer.api.impl.campaign.rulecmd;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignTerrainAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.PlanetSpecAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.econ.MarketAPI.SurveyLevel;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.terrain.AsteroidFieldTerrainPlugin;
import com.fs.starfarer.api.util.Misc.Token;
import com.fs.starfarer.campaign.CampaignEngine;
import com.fs.starfarer.campaign.CampaignEntity;
import com.fs.starfarer.campaign.CampaignPlanet;
import com.fs.starfarer.campaign.RingBand;
import com.fs.starfarer.campaign.StarSystem;
import com.fs.starfarer.campaign.econ.Market;
import com.fs.starfarer.loading.specs.PlanetSpec;
import com.fs.starfarer.api.impl.campaign.ids.Conditions;
import com.fs.starfarer.api.impl.campaign.ids.Planets;
import com.fs.starfarer.api.impl.campaign.procgen.PlanetConditionGenerator;
import com.fs.starfarer.api.impl.campaign.procgen.StarAge;

public class TerraformAccretePlanet extends BaseCommandPlugin
{

	@Override
	public boolean execute(String ruleId, InteractionDialogAPI dialog, List<Token> params, final Map<String, MemoryAPI> memoryMap) {
		if (dialog == null) return false;
		
		SectorEntityToken entity = dialog.getInteractionTarget();
		
		LocationAPI loc=entity.getContainingLocation();
		ArrayList<SectorEntityToken> roidsToRemove = new ArrayList<SectorEntityToken>();
		boolean wasBelt=true;
		for(SectorEntityToken roid : loc.getAsteroids())
		{
			if(roid.getOrbitFocus()==entity.getOrbitFocus())
				roidsToRemove.add(roid);
		}
		for(CampaignTerrainAPI terr : loc.getTerrainCopy())
		{
			if((terr.getPlugin().getClass()==AsteroidFieldTerrainPlugin.class && terr.getOrbitFocus() == entity.getOrbitFocus() && terr.getCircularOrbitRadius()/entity.getCircularOrbitRadius() < 1.1f && terr.getCircularOrbitRadius()/entity.getCircularOrbitRadius() > 0.9f))
			{
				loc.removeEntity(terr);
				wasBelt=false;
			}
			else if(terr.getType().equals("asteroid_belt") && terr.getLocation().x==entity.getOrbitFocus().getLocation().x)
			{
				loc.removeEntity(terr);
			}
		}
		if(wasBelt)
		{
			for(SectorEntityToken token : loc.getAllEntities())
			{
				if(token instanceof RingBand && token.getLocation().x==entity.getOrbitFocus().getLocation().x)
				{
					roidsToRemove.add(token);
				}
			}
		}
		for(SectorEntityToken roid : roidsToRemove)
		{
			loc.removeEntity(roid);
		}
		
		CampaignPlanet newPlanet=new CampaignPlanet((String)null, Global.getSector().getPlayerPerson().getName().getFullName()+"'s Creation", Planets.BARREN, 100f, 0f, 0f, (CampaignEntity) ((StarSystem)loc).getStar());
		newPlanet.setOrbit(entity.getOrbit());
		PlanetSpecAPI myspec = newPlanet.getSpec(); 
		
		for (PlanetSpecAPI spec : Global.getSettings().getAllPlanetSpecs()) {
			if (spec.getPlanetType().equals(Planets.BARREN)) {
				myspec.setAtmosphereColor(spec.getAtmosphereColor());
				myspec.setAtmosphereThickness(spec.getAtmosphereThickness());
				myspec.setAtmosphereThicknessMin(spec.getAtmosphereThicknessMin());
				myspec.setCloudColor(spec.getCloudColor());
				myspec.setCloudRotation(spec.getCloudRotation());
				myspec.setCloudTexture(spec.getCloudTexture());
				myspec.setGlowColor(spec.getGlowColor());
				myspec.setGlowTexture(spec.getGlowTexture());
				myspec.setIconColor(spec.getIconColor());
				myspec.setPlanetColor(spec.getPlanetColor());
				myspec.setStarscapeIcon(spec.getStarscapeIcon());
				myspec.setTexture(spec.getTexture());
				myspec.setUseReverseLightForGlow(spec.isUseReverseLightForGlow());
				((PlanetSpec)myspec).planetType=Planets.BARREN;
				((PlanetSpec)myspec).name=spec.getName();
				((PlanetSpec)myspec).descriptionId=((PlanetSpec)spec).descriptionId;
				break;
			}
		}
		
		newPlanet.applySpecChanges();
		newPlanet.getGraphics();
		Market newMarket=(Market) CampaignEngine.getInstance().createMarket(Global.getSector().genUID(), Global.getSector().getPlayerPerson().getName().getFullName()+"'s Creation", 0);
		newMarket.setSurveyLevel(SurveyLevel.NONE);
		newMarket.setFactionId("neutral");
		newMarket.setPlanetConditionMarketOnly(true);
		newPlanet.setMarket(newMarket);
		newMarket.setPrimaryEntity(newPlanet);
		loc.addEntity(newPlanet);
		newPlanet.setContainingLocation(loc);

		StarSystemAPI system=(StarSystemAPI)loc;
		StarAge systemAge=system.getAge();
		if(systemAge==null)
		{
			systemAge=StarAge.AVERAGE;
		}
		PlanetConditionGenerator.generateConditionsForPlanet(newPlanet, systemAge);

		removeGeneratedResources(newMarket);
		newMarket.addCondition(Conditions.ORE_ULTRARICH);
		newMarket.addCondition(Conditions.RARE_ORE_ULTRARICH);
		newMarket.addCondition(Conditions.VOLATILES_DIFFUSE);
		newMarket.addCondition(Conditions.ORGANICS_COMMON);
		newMarket.reapplyConditions();

		loc.removeEntity(entity);
		
		for(FleetMemberAPI ship : Global.getSector().getPlayerFleet().getFleetData().getMembersListCopy())
		{
			if(ship.getHullSpec().getBaseHullId().equals("planetary_accretor"))
			{
				Global.getSector().getPlayerFleet().getFleetData().removeFleetMember(ship);
				break;
			}
		}
		
		return true;
	}
	private static void removeGeneratedResources(Market market)
	{
		market.removeCondition(Conditions.ORE_SPARSE);
		market.removeCondition(Conditions.ORE_MODERATE);
		market.removeCondition(Conditions.ORE_ABUNDANT);
		market.removeCondition(Conditions.ORE_RICH);
		market.removeCondition(Conditions.ORE_ULTRARICH);

		market.removeCondition(Conditions.RARE_ORE_SPARSE);
		market.removeCondition(Conditions.RARE_ORE_MODERATE);
		market.removeCondition(Conditions.RARE_ORE_ABUNDANT);
		market.removeCondition(Conditions.RARE_ORE_RICH);
		market.removeCondition(Conditions.RARE_ORE_ULTRARICH);

		market.removeCondition(Conditions.VOLATILES_TRACE);
		market.removeCondition(Conditions.VOLATILES_DIFFUSE);
		market.removeCondition(Conditions.VOLATILES_ABUNDANT);
		market.removeCondition(Conditions.VOLATILES_PLENTIFUL);

		market.removeCondition(Conditions.ORGANICS_TRACE);
		market.removeCondition(Conditions.ORGANICS_COMMON);
		market.removeCondition(Conditions.ORGANICS_ABUNDANT);
		market.removeCondition(Conditions.ORGANICS_PLENTIFUL);
	}
}
