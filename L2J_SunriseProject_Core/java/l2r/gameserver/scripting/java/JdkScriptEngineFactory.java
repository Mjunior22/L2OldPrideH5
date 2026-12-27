package l2r.gameserver.scripting.java;

import java.util.List;

import javax.script.ScriptEngine;
import javax.script.ScriptEngineFactory;

/**
 * Motor de scripts .java baseado no compilador do JDK (substitui o java-engine-1.8.jar).
 */
public final class JdkScriptEngineFactory implements ScriptEngineFactory
{
	@Override
	public String getEngineName()
	{
		return "JDK Java Engine";
	}
	
	@Override
	public String getEngineVersion()
	{
		return String.valueOf(Runtime.version().feature());
	}
	
	@Override
	public List<String> getExtensions()
	{
		return List.of("java");
	}
	
	@Override
	public List<String> getMimeTypes()
	{
		return List.of("text/x-java-source");
	}
	
	@Override
	public List<String> getNames()
	{
		return List.of("java");
	}
	
	@Override
	public String getLanguageName()
	{
		return "java";
	}
	
	@Override
	public String getLanguageVersion()
	{
		return getEngineVersion();
	}
	
	@Override
	public Object getParameter(String key)
	{
		return switch (key)
		{
			case ScriptEngine.ENGINE -> getEngineName();
			case ScriptEngine.ENGINE_VERSION -> getEngineVersion();
			case ScriptEngine.NAME -> "java";
			case ScriptEngine.LANGUAGE -> getLanguageName();
			case ScriptEngine.LANGUAGE_VERSION -> getLanguageVersion();
			default -> null;
		};
	}
	
	@Override
	public String getMethodCallSyntax(String obj, String method, String... args)
	{
		return obj + "." + method + "(" + String.join(",", args) + ");";
	}
	
	@Override
	public String getOutputStatement(String toDisplay)
	{
		return "System.out.println(\"" + toDisplay + "\");";
	}
	
	@Override
	public String getProgram(String... statements)
	{
		return String.join(";\n", statements) + ";";
	}
	
	@Override
	public ScriptEngine getScriptEngine()
	{
		return new JdkScriptEngine(this);
	}
}