package com.wb.common;

import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map.Entry;
import java.util.Set;

import org.apache.commons.io.IOUtils;
import org.graalvm.polyglot.Source;
import org.json.JSONArray;
import org.json.JSONObject;

import com.wb.graal.SourceBuffer;
import com.wb.tool.DataSource;
import com.wb.tool.XwlData;
import com.wb.util.FileUtil;
import com.wb.util.JsonUtil;
import com.wb.util.StringUtil;
import com.wb.util.SysUtil;
import com.wb.util.WebUtil;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * The parsed module data.
 */
public class ModuleData {
	/** The closure script. */
	private String closureScript;
	/** Whether the script include parameters that need to be replaced. */
	public boolean hasParam;
	/** Server script compiled source. */
	public Source serverSource;
	/** The module title. */
	public String title;
	/** The module remark. */
	public String remark;
	/** The module tags. */
	public String tags;
	/** The module icon. */
	public String icon;
	/** The module image. */
	public String img;
	/** Module relative path. */
	public String path;
	/** Whether to hide in the menu. */
	public boolean hideInMenu;
	/** Whether to log in to access. */
	public boolean loginRequired;
	/** Server method. */
	public String serverMethod;
	/** Module type. */
	public String moduleType;
	/** Module language. */
	public String language;
	/** Whether to obfuscate. */
	public boolean obfuscate;
	/** Last modified. */
	public String lastModified;
	/** The client script. */
	public String clientScript;
	/** Whether module has client script. */
	public boolean hasClientScript;
	/** Display title. */
	public String displayTitle;
	/** Required url list. */
	public JSONArray libList;
	/** Whether xwl component exists. */
	public boolean hasXwl;
	/** Whether state data exists. */
	public boolean hasStateData;
	/** Whether module bind data exists. */
	public boolean hasModuleBind;
	/** Current folder base on the module path */
	private String currentFolder;
	/** UI theme. */
	private String theme;
	/** HTML segment0. */
	private String html0;
	/** HTML segment1. */
	private String html1;
	/** HTML segment2. */
	private String html2;
	/** HTML segment3. */
	private String html3;
	/** Xwl component links */
	private JSONArray xwlLinks;
	/** State id map. */
	public HashMap<String, String> stateMap;
	/** Bind module map. */
	public HashMap<String, String> moduleMap;
	/** Xwl component map. */
	public HashMap<String, XwlData> xwlMap;
	/** URL list */
	private ArrayList<String> urlList;
	/** Closure link list */
	private JSONArray closureLinks;
	/** Control meta object. */
	private static JSONObject controls;

	/**
	 * Load and initialize.
	 */
	public static synchronized void load() throws Exception {
		loadControls();
	}

	/**
	 * Load controls to the buffer.
	 */
	private static void loadControls() throws Exception {
		controls = JsonUtil.readObject(new File(Base.path, "wb/system/controls.json"));
	}

	/**
	 * The ModuleData constructor.
	 * @param content Module content text.
	 * @param relPath Module relative path.
	 * @param time Last modified.
	 */
	public ModuleData(String content, String relPath, long time) throws Exception {
		stateMap = new HashMap<>();
		moduleMap = new HashMap<>();
		xwlMap = new HashMap<>();
		urlList = new ArrayList<>();
		xwlLinks = new JSONArray();
		closureLinks = new JSONArray();
		currentFolder = "wb/modules/" + relPath.substring(0, relPath.lastIndexOf('/') + 1);
		parse(content, relPath, time);
	}

	/**
	 * Get module closure script.
	 * @return closure script.
	 */
	public String getClosureScript() {
		return closureScript;
	}

	/**
	 * Get the full HTML script.
	 * @param lang Fit language.
	 * @param theme UI theme.
	 * @param tzOffset Time zone offset.
	 * @param fontSize Font size.
	 * @return Full HTML or null if not available.
	 */
	public String getHtml(String lang, String theme, String tzOffset, String fontSize) {
		String title = displayTitle.startsWith("@") ? Str.langFormat(lang, displayTitle.substring(1))
				: displayTitle;
		StringBuilder buf = new StringBuilder();

		buf.append("<!DOCTYPE html>\n<html class=\"w-x w-y w-z\" lang=\"");
		buf.append(lang);
		if (tzOffset != null) {
			buf.append("\" timezone=\"");
			buf.append(tzOffset);
		}
		if (fontSize != null) {
			buf.append("\" fs=\"");
			buf.append(fontSize);
		}
		if (Config.verifyCode) {
			buf.append("\" verifycode=\"1");
		}
		buf.append(html0);
		buf.append(title);
		buf.append(html1);
		buf.append(StringUtil.select(this.theme, theme));
		buf.append(html2);
		buf.append(lang);
		buf.append(html3);
		return buf.toString();
	}

	/**
	 * Get the server-side script source code.
	 * @return Source script or null if none was found.
	 */
	public String getServerScript() {
		if (serverSource == null)
			return null;
		else
			return serverSource.getCharacters().toString();
	}

	/**
	 * Load status data and set the data to the corresponding properties of the request.
	 * @param request Request object.
	 */
	public void loadStateData(HttpServletRequest request) throws Exception {
		String sql = "select sid,svalue from wb_resource where sid in ("
				+ "?,".repeat(stateMap.size() * 2 - 1) + "?)";
		ResultSet rs = null;
		PreparedStatement st = null;
		Connection conn;
		String key, value, id;
		String prefix = WebUtil.getUserid(request) + "@state.";
		String forAllPrefix = "system@state.";
		InputStream is;
		int i = 1, len = prefix.length(), forAllLen = forAllPrefix.length();
		Set<Entry<String, String>> es;
		boolean forAll;

		conn = DataSource.getConnection();
		try {
			st = conn.prepareStatement(sql);
			es = stateMap.entrySet();
			for (var e : es) {
				st.setString(i++, prefix + e.getKey());
				st.setString(i++, forAllPrefix + e.getKey());
			}
			rs = st.executeQuery();
			while (rs.next()) {
				key = rs.getString(1);
				forAll = key.startsWith(forAllPrefix);
				if (forAll)
					key = key.substring(forAllLen);
				else
					key = key.substring(len);
				is = rs.getBinaryStream(2);
				try {
					value = StringUtil.quote(IOUtils.toString(is, StandardCharsets.UTF_8), true);
				} finally {
					is.close();
				}
				id = stateMap.get(key);
				if (forAll && request.getAttribute(id) == null || !forAll)
					request.setAttribute(id, value);
			}
		} finally {
			SysUtil.close(rs);
			SysUtil.close(st);
			SysUtil.close(conn);
		}
	}

	/**
	 * Load bind module permission data.
	 * @param request Request object.
	 */
	public void loadModuleBind(HttpServletRequest request) throws Exception {
		var es = moduleMap.entrySet();
		for (var e : es) {
			request.setAttribute(e.getValue(), Perm.permit(e.getKey(), request));
		}
	}

	/**
	 * Load bind module permission data.
	 * @param request The request.
	 * @param response The response.
	 * @param paramNames Parameter names, null for none.
	 * @param paramValues Parameter values, null for none.
	 */
	public void loadXwl(HttpServletRequest request, HttpServletResponse response, String[] paramNames,
			Object[] paramValues) throws Throwable {
		String script, container;
		var es = xwlMap.entrySet();
		XwlData xwlData;
		ModuleData module;
		boolean hasXwlLinks;

		xwlLinks.clear();
		for (var e : es) {
			xwlData = e.getValue();
			module = Xwl.get(xwlData.path);
			if (module == null)
				throw new RuntimeException("Module \"" + xwlData.path + "\" not found.");
			if (module.serverSource != null)
				Xwl.executeScript(module, request, response, paramNames, paramValues);
			if (module.serverMethod != null)
				SysUtil.executeMethod(module.serverMethod, request, response, paramNames, paramValues);
			if (module.hasXwl)
				module.loadXwl(request, response, paramNames, paramValues);
			if (module.hasStateData)
				module.loadStateData(request);
			if (module.hasModuleBind)
				module.loadModuleBind(request);
			if (module.xwlLinks.length() > 0)
				distinctLinks(xwlLinks, module.xwlLinks);
			script = module.getClosureScript();
			if (script == null) {
				script = "";
			} else if (module.hasParam) {
				script = WebUtil.replaceParams(script, request);
			}
			if (script.startsWith("$$^xwl")) {
				var pos = script.indexOf("^$*%!");
				var links = (JSONArray) new JSONObject(script.substring(6, pos)).opt("links");
				if (links != null)
					distinctLinks(xwlLinks, links);
				container = xwlData.container;
				if (container == null)
					container = "";
				else
					container = ", " + container
							.substring((container.indexOf('{') + 1), container.lastIndexOf('}')).trim();
				script = "{cname: \"container\"" + container
						+ ", events: {ready(){\nlet container=this, scope;\nscope=app[\"" + xwlData.cid
						+ "\"]=(" + script.substring(pos + 5) + ")(app, this"
						+ (xwlData.params == null ? "" : (", " + xwlData.params)) + ");"
						+ (xwlData.ready == null ? "" : ("\n" + xwlData.ready)) + "\n}}}";
			}
			request.setAttribute(e.getKey(), script);
		}
		hasXwlLinks = xwlLinks.length() > 0;
		if (hasXwlLinks) {
			request.setAttribute("$htmlLinks", getLinks(xwlLinks, false));
		}
		if (hasXwlLinks || closureLinks.length() > 0) {
			JSONArray allLinks;

			if (hasXwlLinks) {
				allLinks = new JSONArray();
				allLinks.putAll(closureLinks);
				distinctLinks(allLinks, xwlLinks);
			} else {
				allLinks = closureLinks;
			}
			request.setAttribute("$closureLinks", ",\"links\":" + allLinks.toString());
		}
	}

	/**
	 * Parse module file.
	 * @param content Module content text.
	 * @param relPath Module relative path.
	 * @param time Last modified.
	 */
	private void parse(String content, String relPath, long time) throws Exception {
		String serverScript, trimText;
		JSONObject rootNode, propNode;

		libList = new JSONArray();
		try {
			trimText = content.trim();
			if (trimText.startsWith("{"))
				rootNode = new JSONObject(content);
			else
				rootNode = JsonUtil.yamlToJson(content);
		} catch (Throwable e) {
			throw new RuntimeException("Invalid XWL file: " + relPath);
		}
		hasParam = content.contains("_$") && content.contains("$_");
		propNode = (JSONObject) rootNode.opt("properties");
		path = relPath;
		lastModified = Long.toString(time);
		tags = (String) rootNode.opt("tags");
		remark = (String) propNode.opt("remark");
		title = (String) rootNode.opt("title");
		displayTitle = (String) propNode.opt("title");
		if (StringUtil.isEmpty(displayTitle)) {
			displayTitle = title;
			if (StringUtil.isEmpty(displayTitle))
				displayTitle = FileUtil.removeExtension(path);
		}
		icon = (String) rootNode.opt("icon");
		img = (String) rootNode.opt("img");
		hideInMenu = getBool(rootNode, "hideInMenu", false);
		loginRequired = getBool(propNode, "loginRequired", true);
		serverMethod = (String) propNode.opt("serverMethod");
		moduleType = (String) propNode.opt("moduleType");
		language = (String) propNode.opt("language");
		if (language != null)
			language = Str.optLanguage(language);
		theme = (String) propNode.opt("theme");
		if ("true".equals(theme))
			theme = "classic";
		else if ("false".equals(theme))
			theme = "dark";
		obfuscate = getBool(propNode, "obfuscate", false);
		serverScript = (String) propNode.opt("serverScript");
		if (serverScript != null) {
			serverSource = Source.newBuilder("js", SourceBuffer.createFunction(serverScript),
					SourceBuffer.sourceDomain + relPath).build();
		}
		if (!rootNode.has("events") && !rootNode.has("items") && !propNode.has("bodyTag")
				&& !propNode.has("cls") && !propNode.has("head") && !propNode.has("links")
				&& !propNode.has("style") && !propNode.has("title")) {
			//No client script
			hasClientScript = false;
			closureScript = null;
		} else {
			hasClientScript = true;
			createClientScript(rootNode);
			parseRuns(rootNode);
			hasStateData = stateMap.size() > 0;
			hasModuleBind = moduleMap.size() > 0;
			hasXwl = xwlMap.size() > 0;
			if (hasStateData || hasModuleBind || hasXwl)
				hasParam = true;
			closureScript = createClosureScript(propNode);
			createHtml(propNode);
		}
	}

	/**
	 * Parse runnable properties.
	 * @param rootNode The module root node.
	 */
	private void parseRuns(JSONObject rootNode) {
		Object val;
		JSONObject jo;
		Set<String> names;

		val = rootNode.opt("stateMap");
		if (val != null) {
			jo = (JSONObject) val;
			names = jo.keySet();
			for (String name : names)
				stateMap.put(name, (String) jo.opt(name));
		}
		val = rootNode.opt("moduleMap");
		if (val != null) {
			jo = (JSONObject) val;
			names = jo.keySet();
			for (String name : names)
				moduleMap.put(name, (String) jo.opt(name));
		}
		val = rootNode.opt("xwlMap");
		if (val != null) {
			XwlData xwlData;
			JSONObject xwlObj;

			jo = (JSONObject) val;
			names = jo.keySet();
			for (String name : names) {
				xwlData = new XwlData();
				xwlObj = (JSONObject) jo.opt(name);
				xwlData.path = (String) xwlObj.opt("path");
				xwlData.cid = (String) xwlObj.opt("cid");
				xwlData.ready = (String) xwlObj.opt("ready");
				xwlData.params = (String) xwlObj.opt("params");
				xwlData.container = (String) xwlObj.opt("container");
				xwlMap.put(name, xwlData);
			}
		}
	}

	/**
	 * Parse the component nodes and get the script.
	 * @param items Component list.
	 * @param processType Processing type, 0: All as components, 1: All as attributes,
	 * 2: Only components, 3: Only attributes.
	 * @return Component list script.
	 */
	private String parseItems(JSONArray items, int processType) {
		StringBuilder buf = new StringBuilder();
		JSONObject jo;
		int i, j;
		boolean addComma = false, isProp = processType == 1 || processType == 3, isAll = processType < 2;

		if (!isProp)
			buf.append('[');
		if (items != null) {
			j = items.length();
			for (i = 0; i < j; i++) {
				jo = (JSONObject) items.opt(i);
				if (isAll || (isComponent(jo) ? 2 : 3) == processType) {
					if (addComma || isProp)
						buf.append(", ");
					buf.append(parseItem(jo, !isProp));
					if (!addComma)
						addComma = true;
				}
			}
		}
		if (!isProp)
			buf.append("\n]");
		return buf.toString();
	}

	/**
	 * Parse component node and get scripts.
	 * @param item Component node.
	 * @param isComp Whether the node is a component or attribute, false attribute, true component.
	 * @return Node script.
	 */
	private String parseItem(JSONObject item, boolean isComp) {
		String id, value, trimedValue, type, xwlPath, cname, tagEvents, params;
		JSONObject jo, meta, propMeta, eventMeta;
		JSONArray items;
		Set<String> names;
		StringBuilder buf = new StringBuilder();
		boolean isCt, isScript, isXwl, isFirst = true;
		XwlData xwlData;
		int pos1, pos2;
		JSONArray libs;

		cname = (String) item.opt("cls");
		meta = (JSONObject) controls.opt(cname);
		if (meta == null)
			throw new RuntimeException("Class \"" + cname + "\" not found.");
		libs = (JSONArray) meta.opt("libs");
		if (libs != null)
			libList.putAll(libs);
		propMeta = meta.optJSONObject("properties");
		jo = (JSONObject) item.opt("properties");
		cname = StringUtil.select((String) jo.opt("cname"), (String) meta.opt("cname"));
		isCt = (Boolean) meta.opt("isCt");
		items = (JSONArray) item.opt("items");
		isScript = cname.equals("script");
		isXwl = cname.equals("xwl");
		if (!isComp && !isScript && !isXwl) {
			buf.append(jo.opt("cid"));
			buf.append(':');
		}
		if (isScript) {
			value = (String) jo.opt("script");
			if (!StringUtil.isEmpty(value)) {
				buf.append(value);
			}
			if (items != null) {
				value = parseItems(items, 3);
				if (value.length() > 0)
					buf.append(value);
				if (hasComponent(items)) {
					buf.append(", items: ");
					buf.append(parseItems(items, 2));
				}
			}
		} else if (isXwl) {
			xwlPath = (String) jo.opt("path");
			if (xwlPath != null) {
				id = SysUtil.getId();
				xwlData = new XwlData();
				xwlData.path = FileUtil.getXwlPath(xwlPath, currentFolder);
				xwlData.cid = (String) jo.opt("cid");
				xwlData.ready = (String) jo.opt("ready");
				xwlData.params = (String) jo.opt("params");
				xwlData.container = (String) jo.opt("container");
				xwlMap.put(id, xwlData);
				buf.append("_$");
				buf.append(id);
				buf.append("$_ ");
			}
		} else if (cname.equals("array")) {
			buf.append(parseItems(items, 0));
		} else {
			buf.append("\n{");
			if (meta.has("implicit") || jo.has("cname")) {
				isFirst = true;
			} else {
				buf.append("cname: \"");
				buf.append(cname);
				buf.append("\"");
				isFirst = false;
			}
			names = jo.keySet();
			for (String name : names) {
				if (!isComp && (name.equals("cid") || name.equals("isProperty"))
						|| name.equals("tagProperties") || name.equals("tagEvents"))
					continue;
				type = (String) propMeta.opt(name);
				if (type == null)
					continue;
				if (isFirst)
					isFirst = false;
				else
					buf.append(", ");
				value = jo.optString(name);
				if ("stateId".equals(name)) {
					id = stateMap.get(value);
					if (id == null) {
						id = SysUtil.getId();
						stateMap.put(value, id);
					}
					buf.append("stateData: \"_$");
					buf.append(id);
					buf.append("$_\", ");
				} else if ("bindModule".equals(name)) {
					value = FileUtil.getXwlPath(value, currentFolder);
					id = moduleMap.get(value);
					if (id == null) {
						id = SysUtil.getId();
						moduleMap.put(value, id);
					}
					buf.append("visible: _$");
					buf.append(id);
					buf.append("$_, ");
				}
				buf.append(name);
				if (type.startsWith("*")) {
					//function
					buf.append('(');
					buf.append(type.substring(1));
					buf.append("){\n");
					buf.append(value);
					buf.append("\n}");
				} else {
					//non function
					buf.append(": ");
					if (value.startsWith("@")) {
						//direct output variable starts with "@"
						value = value.substring(1);
					} else if (type.endsWith("String")) {
						value = StringUtil.quote(value);
					} else if (type.equals("Enum") || type.equals("Boolean") || type.equals("Number")
							|| type.equals("Mix") || type.startsWith("Date") || type.startsWith("Time")
							|| type.startsWith("DateTime") || type.startsWith("YearMonth")) {
						if (!"true".equals(value) && !"false".equals(value) && !"null".equals(value)
								&& !"undefined".equals(value) && !(trimedValue = value.trim()).startsWith("{")
								&& !trimedValue.startsWith("[") && !trimedValue.startsWith("(")
								&& !trimedValue.startsWith("\"") && !trimedValue.startsWith("\'")
								&& !StringUtil.isFloat(value)
								&& (!value.startsWith("_$") || !value.endsWith("$_")))
							value = StringUtil.quote(value);
					}
					buf.append(value);
				}
			}
			//add configs properties
			if (items != null) {
				if (isCt) {
					value = parseItems(items, 3);
					if (value.length() > 0)
						buf.append(value);
				} else {
					value = parseItems(items, 1);
					if (value.length() > 0)
						buf.append(value);
				}
			}
			value = (String) jo.opt("tagProperties");
			if (value != null) {
				pos1 = value.indexOf('{');
				pos2 = value.lastIndexOf('}');
				buf.append(", ");
				if (pos1 > -1 && pos2 > pos1) {
					buf.append(value.substring(pos1 + 1, pos2));
				} else {
					buf.append(value);
				}
			}
			tagEvents = (String) jo.opt("tagEvents");
			jo = (JSONObject) item.opt("events");
			if (jo != null || tagEvents != null) {
				isFirst = true;
				buf.append(", events:{");
				if (jo != null) {
					names = jo.keySet();
					eventMeta = (JSONObject) meta.opt("events");
					for (String name : names) {
						params = (String) eventMeta.opt(name);
						if (params != null) {
							if (isFirst)
								isFirst = false;
							else
								buf.append(',');
							value = (String) jo.opt(name);
							buf.append('\n');
							buf.append(name);
							buf.append('(');
							buf.append(params);
							buf.append("){\n");
							buf.append(value);
							buf.append("\n}");
						}
					}
				}
				if (tagEvents != null) {
					pos1 = tagEvents.indexOf('{');
					pos2 = tagEvents.lastIndexOf('}');
					if (!isFirst)
						buf.append(", ");
					if (pos1 > -1 && pos2 > pos1) {
						buf.append(tagEvents.substring(pos1 + 1, pos2));
					} else {
						buf.append(tagEvents);
					}
				}
				buf.append("\n}");
			}

			if (items != null && isCt && hasComponent(items)) {
				buf.append(", items: ");
				buf.append(parseItems(items, 2));
			}
			buf.append('}');
		}
		return buf.toString();
	}

	/**
	 * Determine whether the component is a non attribute component.
	 * @param comp Component object.
	 * @return false property, true non property.
	 */
	private boolean isComponent(JSONObject comp) {
		String cls = (String) comp.opt("cls");
		JSONObject props = (JSONObject) comp.opt("properties");

		return !cls.equals("Wb.Array") && !getBool(props, "isProperty", false);
	}

	/**
	 * Determine if there are non attribute components in the component list.
	 * @param items Component list.
	 * @return true exists, false not exists.
	 */
	private boolean hasComponent(JSONArray items) {
		int i, j;

		j = items.length();
		for (i = 0; i < j; i++) {
			if (isComponent((JSONObject) items.opt(i)))
				return true;
		}
		return false;
	}

	/**
	 * Traverse the module and generate the module client JS script.
	 * @param rootNode Module root node.
	 * @return The module JS script.
	 */
	private void createClientScript(JSONObject rootNode) {
		StringBuilder buf = new StringBuilder();
		JSONObject eventNode = (JSONObject) rootNode.opt("events");
		JSONArray items = (JSONArray) rootNode.opt("items");
		String script;

		if (eventNode != null) {
			script = (String) eventNode.opt("initialize");
			if (script != null) {
				buf.append(script);
			}
		}
		if (items != null) {
			int i, j = items.length();

			for (i = 0; i < j; i++) {
				appendIf(buf, "Wb.make(app, ");
				buf.append(parseItem((JSONObject) items.opt(i), true));
				buf.append("\n);");
			}
		}
		if (eventNode != null) {
			script = (String) eventNode.opt("finalize");
			appendIf(buf, script);
			script = (String) eventNode.opt("beforeunload");
			if (script != null) {
				appendIf(buf, "Wb.onUnload(parentContainer, () => {\n");
				buf.append(script);
				buf.append("\n});");
			}
		}
		this.clientScript = buf.toString();
	}

	/**
	 * Add the specified text to StringBuilder. If the text is not empty and StringBuilder 
	 * already has text, a line break will be added first.
	 * @param buf StringBuilder object.
	 * @param text Added Text.
	 */
	private void appendIf(StringBuilder buf, String text) {
		if (!StringUtil.isEmpty(text)) {
			if (buf.length() > 0)
				buf.append('\n');
			buf.append(text);
		}
	}

	/**
	 * Create client closure script.
	 * @param propNode Property node.
	 * @return HTML script.
	 */
	private String createClosureScript(JSONObject propNode) {
		JSONObject jo = new JSONObject();
		String val;
		StringBuilder buf = new StringBuilder();

		jo.put("title", displayTitle);
		jo.put("url", path);
		if (StringUtil.isEmpty(icon)) {
			if (StringUtil.isEmpty(img))
				jo.put("icon", "module");
			else
				jo.put("img", img);
		} else
			jo.put("icon", icon);
		val = (String) propNode.opt("links");
		if (val != null) {
			distinctLinks(closureLinks, qualifyLinks(parseArray(val)));
		}
		if (libList.length() > 0)
			distinctLinks(closureLinks, libList);
		buf.append("$$^xwl");
		if (hasXwl) {
			val = jo.toString();
			buf.append(val.substring(0, val.length() - 1));
			buf.append("_$$closureLinks$_}");
		} else {
			if (closureLinks.length() > 0)
				jo.put("links", closureLinks);
			val = jo.toString();
			buf.append(val);
		}
		buf.append("^$*%!");
		buf.append(
				"(parentApp, parentContainer, parentParams) => {\nlet app = {parentApp, parentContainer, parentParams}, xpath='m?xwl="
						+ path.substring(0, path.length() - 4) + "', xurl=xpath.xurl;");
		appendIf(buf, clientScript);
		appendIf(buf, "return app;\n}");
		return buf.toString();
	}

	/**
	 * Qualify links
	 * @param array Links array.
	 * @return Links array self.
	 */
	private JSONArray qualifyLinks(JSONArray array) {
		int i, j = array.length();
		Object value;
		JSONObject jo = null;
		String url;
		boolean isJson;

		for (i = 0; i < j; i++) {
			value = array.get(i);
			isJson = value instanceof JSONObject;
			if (isJson) {
				jo = (JSONObject) value;
				url = jo.optString("url");
			} else {
				url = (String) value;
			}
			if (url.contains("./")) {
				if (url.startsWith("./") || url.startsWith("../"))
					url = currentFolder + url;
				url = FileUtil.normalize(url);
			}
			if (isJson)
				jo.put(url, url);
			else
				array.put(i, url);
		}
		return array;
	}

	/**
	 * Parse the JSONarray string into a JSON object.
	 * @param ja JSONArray text.
	 * @return JSON object, returns an empty JSONarray if an error occurs.
	 */
	private JSONArray parseArray(String ja) {
		try {
			return new JSONArray(ja);
		} catch (Throwable e) {
			return new JSONArray();
		}
	}

	/**
	 * Create HTML script fragments, multiple HTML fragments can be merged with client specified
	 * attributes to form a complete HTML script.
	 * @param propNode Property node.
	 */
	private void createHtml(JSONObject propNode) {
		StringBuilder buf1 = new StringBuilder();
		StringBuilder buf2 = new StringBuilder();
		StringBuilder buf3 = new StringBuilder();
		String str;
		JSONArray links;

		html0 = "\">\n<head>\n<meta charset=\"UTF-8\">\n<meta name=\"viewport\" content=\"width=device-width"
				+ ", user-scalable=0\">\n<meta name=\"keywords\" content=\"web rapid development platform\">\n"
				+ "<meta name=\"description\" content=\"Welcome to www.geejing.com, we provide excellent"
				+ " development solutions.\">\n<title>";
		buf1.append("</title>\n<link rel=\"icon\" href=\"wb/images/app/favicon.ico\">");
		//Custom header
		str = (String) propNode.opt("head");
		if (str != null) {
			buf1.append('\n');
			buf1.append(str);
		}
		//Required links
		buf1.append("\n<link rel=\"stylesheet\" href=\"wb/css/iconfont.css\">\n");
		buf1.append("<link rel=\"stylesheet\" href=\"wb/css/");
		html1 = buf1.toString();
		buf2.append("-wb.css\">");
		buf2.append("\n<script src=\"wb/js/locale/wb-");
		html2 = buf2.toString();
		buf3.append(".js\"></script>");
		buf3.append("\n<script src=\"wb/js/wb.js\"></script>");
		buf3.append("\n<script src=\"wb/js/wb-client.js\"></script>");
		//User links
		str = (String) propNode.opt("links");
		if (str == null) {
			links = Config.links;
		} else {
			links = JsonUtil.join(Config.links, qualifyLinks(parseArray(str)));
		}
		if (libList.length() > 0)
			links = JsonUtil.join(links, libList);
		buf3.append(getLinks(links, true));
		if (hasXwl)
			buf3.append("_$$htmlLinks$_");
		buf3.append("\n</head>\n<body");
		str = (String) propNode.opt("cls");
		if (str != null) {
			buf3.append(" class=\"");
			buf3.append(str);
			buf3.append('"');
		}
		str = (String) propNode.opt("style");
		if (str != null) {
			buf3.append(" style=\"");
			buf3.append(str);
			buf3.append('"');
		}
		str = (String) propNode.opt("bodyTag");
		if (str != null) {
			buf3.append(' ');
			buf3.append(str);
		}
		buf3.append(
				">\n<script type=\"module\">\nWb.onLoad(() => {\nlet parentApp, parentContainer, parentParams, app="
						+ "globalThis.app={parentApp, parentContainer, parentParams}, xpath='m?xwl="
						+ path.substring(0, path.length() - 4) + "', xurl=xpath.xurl;");
		appendIf(buf3, clientScript);
		appendIf(buf3, "app.onLoad?.call(app, app);\nreturn app;\n});\n</script>\n</body>\n</html>");
		html3 = buf3.toString();
	}

	/**
	 * Get HTML links script.
	 * @param links Link items.
	 * @param staticLink Whether the link is static.
	 * @return Links script.
	 */
	private String getLinks(JSONArray links, boolean staticLink) {
		Object link;
		int i, j;
		JSONObject linkObject;
		String url, urlType;
		boolean isAsync;
		StringBuilder buf;
		ArrayList<String> allList;

		j = links.length();
		if (j == 0)
			return "";
		buf = new StringBuilder();
		allList = new ArrayList<>();
		allList.addAll(urlList);
		for (i = 0; i < j; i++) {
			link = links.opt(i);
			if (link instanceof JSONObject) {
				linkObject = (JSONObject) link;
				url = linkObject.optString("url");
				urlType = linkObject.optString("type");
				isAsync = linkObject.optBoolean("async");
			} else {
				url = (String) link;
				urlType = null;
				isAsync = false;
			}
			if (allList.contains(url))
				continue;
			allList.add(url);
			if (StringUtil.isEmpty(urlType))
				urlType = FileUtil.getFileExt(url);
			if (urlType.equals("css")) {
				buf.append("\n<link rel=\"stylesheet\" href=\"");
				buf.append(url);
				buf.append("\">");
			} else {
				buf.append("\n<script src=\"");
				buf.append(url);
				buf.append('"');
				if (urlType.equals("mjs"))
					buf.append(" type=\"module\"");
				if (isAsync)
					buf.append(" async");
				buf.append("></script>");
			}
		}
		if (staticLink)
			urlList.addAll(allList);
		return buf.toString();
	}

	/**
	 * Distinct add new links to source links.
	 * @param source Source links.
	 * @param newLinks New links.
	 */
	private void distinctLinks(JSONArray source, JSONArray newLinks) {
		int i, l1, l2 = newLinks.length();

		if (l2 == 0)
			return;
		HashSet<String> urls = new HashSet<>();
		Object object;
		String url;

		l1 = source.length();
		for (i = 0; i < l1; i++) {
			object = source.opt(i);
			if (object instanceof String)
				url = (String) object;
			else
				url = ((JSONObject) object).optString("url");
			urls.add(url);
		}
		for (i = 0; i < l2; i++) {
			object = newLinks.opt(i);
			if (object instanceof String)
				url = (String) object;
			else
				url = ((JSONObject) object).optString("url");
			if (urls.contains(url))
				continue;
			urls.add(url);
			source.put(object);
		}
	}

	/**
	 * Gets the Boolean value of the JSON object's specified name property.
	 * @param jo JSON object.
	 * @param name Property name.
	 * @param defaultValue Default value for null.
	 * @return Property value.
	 */
	private boolean getBool(JSONObject jo, String name, boolean defaultValue) {
		String value = jo.optString(name, null);
		if (value == null)
			return defaultValue;
		else
			return Boolean.parseBoolean(value);
	}
}