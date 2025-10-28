// hooks/after_prepare/embed-watch-app.js

/**
 * Cordova hook script to embed a watchOS app into the iOS project after prepare.
 * 
 * This script performs the following actions:
 * 1. Copies the watchOS app source files (excluding tests) into the iOS platform project.
 * 2. Modifies the build.xcconfig to add necessary header and framework search paths.
 * 3. Updates the Xcode project to include the watchOS target, set up build phases,
 *    and configure build settings for both iOS and watchOS targets.
 * 
 * The script uses traditional PBXGroup with explicit file references (compatible with
 * objectVersion 52 and CocoaPods 1.16.2) rather than the newer PBXFileSystemSynchronizedRootGroup
 * which requires objectVersion 70.
 * 
 * This script can also be run directly for debugging purposes, using a mock context.
 */

const fs = require('fs-extra');
const path = require('path');
const xcode = require('xcode');

const iosPlatformRelativePath = 'platforms/ios';
const watchXcodeProjectName = "Wearable Plugin watchOS example"
const watchAppTargetName = `${watchXcodeProjectName} Watch App`;
const watchAppRelativePath = `../watchos-app/${watchXcodeProjectName}`;
const watchAppSrcRelativePath = `${watchAppRelativePath}/${watchAppTargetName}`;
const cordovaAppXcodeProjectName = 'Wearable Plugin example';
const iOSAppBundleId = 'uk.co.workingedge.cordova.plugin.wearable.example';
const watchAppBundleId = `${iOSAppBundleId}.watchkitapp`;

// Mock context for direct execution (debugging)
function getMockContext() {
    const projectRoot = path.resolve(__dirname, '../..');
    return {
        hook: 'after_prepare',
        opts: {
            platforms: ['ios'],
            options: { argv: [] },
            verbose: false,
            silent: false,
            nohooks: [],
            searchpath: undefined,
            save: false,
            projectRoot: projectRoot,
            cordova: { 
                platforms: ['ios'], 
                plugins: [], 
                version: '12.0.2' 
            },
            paths: [path.join(projectRoot, 'platforms/ios/www')]
        },
        cmdLine: 'direct-execution',
        scriptLocation: __filename
    };
}

// Helper function to recursively get all Swift files in a directory
function getSwiftFiles(dir) {
    const files = [];
    
    function traverse(currentPath) {
        const entries = fs.readdirSync(currentPath, { withFileTypes: true });
        
        for (const entry of entries) {
            const fullPath = path.join(currentPath, entry.name);
            
            if (entry.isDirectory()) {
                // Skip certain directories
                if (!entry.name.startsWith('.') && 
                    entry.name !== 'build' && 
                    entry.name !== 'DerivedData') {
                    traverse(fullPath);
                }
            } else if (entry.isFile() && entry.name.endsWith('.swift')) {
                files.push(fullPath);
            }
        }
    }
    
    traverse(dir);
    return files;
}


async function embedWatchApp(context) {
    try {
        if (context.opts.platforms.indexOf('ios') === -1) {
            console.log('iOS platform not found, skipping...');
            return;
        }

        const projectRoot = context.opts.projectRoot;
        const iosPath = path.join(projectRoot, iosPlatformRelativePath);
        const watchSourcePath = path.join(projectRoot, watchAppSrcRelativePath);

        console.log('Project root:', projectRoot);
        console.log('iOS path:', iosPath);
        console.log('Watch source path:', watchSourcePath);

        // Check if watch source exists
        if (!fs.existsSync(watchSourcePath)) {
            console.error('Watch app source not found at:', watchSourcePath);
            return;
        }

        console.log('Embedding watch app into iOS project...');
        
        // 1. Copy watch app source files into iOS project
        const watchDestPath = path.join(iosPath, watchAppTargetName);
        
        if (fs.existsSync(watchDestPath)) {
            console.log(`Watch app already exists at: ${watchDestPath} - aborting embed.`);
            return;
        }
        
        console.log('Copying watch app from', watchSourcePath, 'to', watchDestPath);
        await fs.copy(watchSourcePath, watchDestPath);
        console.log('Watch app files copied successfully.');
        
        console.log('Copying watch app from', watchSourcePath, 'to', watchDestPath);
        await fs.copy(watchSourcePath, watchDestPath);
        console.log('Watch app files copied successfully.');

        // 2. Modify build.xcconfig to add header and framework search paths
        const buildXcconfigPath = path.join(iosPath, 'cordova', 'build.xcconfig');
        console.log('Updating build.xcconfig at:', buildXcconfigPath);
        
        if (fs.existsSync(buildXcconfigPath)) {
            let xcconfig = fs.readFileSync(buildXcconfigPath, 'utf8');
            
            // Add CordovaLib/include to HEADER_SEARCH_PATHS if not already present
            if (!xcconfig.includes('"$(PROJECT_DIR)/CordovaLib/include"')) {
                xcconfig = xcconfig.replace(
                    /HEADER_SEARCH_PATHS = "([^"]*)" "([^"]*)" "([^"]*)" "([^"]*)"/,
                    'HEADER_SEARCH_PATHS = "$1" "$2" "$3" "$4" "$(PROJECT_DIR)/CordovaLib/include"'
                );
            }
            
            // Add FRAMEWORK_SEARCH_PATHS if not already present
            if (!xcconfig.includes('FRAMEWORK_SEARCH_PATHS')) {
                xcconfig = xcconfig.replace(
                    /HEADER_SEARCH_PATHS = (.+)\nOTHER_LDFLAGS = -ObjC/,
                    'HEADER_SEARCH_PATHS = $1\nFRAMEWORK_SEARCH_PATHS = $(inherited) "$(PROJECT_DIR)/CordovaLib/build/$(CONFIGURATION)$(EFFECTIVE_PLATFORM_NAME)"\nOTHER_LDFLAGS = -ObjC'
                );
            }
            
            // Add Swift bridging header settings if not already present
            if (!xcconfig.includes('SWIFT_ENABLE_EXPLICIT_MODULES')) {
                xcconfig = xcconfig.replace(
                    /OTHER_LDFLAGS = -ObjC\n/,
                    'OTHER_LDFLAGS = -ObjC\n\n// Allow bridging header to see system frameworks\nSWIFT_INCLUDE_PATHS = $(inherited) $(SDKROOT)/System/Library/Frameworks\n// Disable dependency scanning for bridging header to avoid module issues\nSWIFT_ENABLE_EXPLICIT_MODULES = NO\n'
                );
            }
            
            fs.writeFileSync(buildXcconfigPath, xcconfig);
            console.log('build.xcconfig updated successfully');
        } else {
            console.error('build.xcconfig not found at:', buildXcconfigPath);
        }
        
        // 2. Modify Xcode project to add search paths to iOS target and clear bridging header for watch target
        const projectPath = path.join(iosPath, `${cordovaAppXcodeProjectName}.xcodeproj`, 'project.pbxproj');
        console.log('Modifying Xcode project at:', projectPath);
        
        if (!fs.existsSync(projectPath)) {
            console.error('Xcode project not found at:', projectPath);
            return;
        }
        
        const project = xcode.project(projectPath);
        
        await new Promise((resolve, reject) => {
            project.parse((err) => {
                if (err) {
                    console.error('Error parsing Xcode project:', err);
                    return reject(err);
                }
                
                console.log('Configuring iOS target build settings...');
                
                // Ensure objectVersion is 52 for CocoaPods compatibility:
                // Xcode 26.0 sets objectVersion to 70 by default e.g. when adding new targets
                // Cocopods v1.16.2 is currently the latest version and does not support objectVersion 70
                // because it depends on xcodeproj v1.27.0 but objectVersion 70 support was added in xcodeproj v1.28.0
                const pbxProject = project.pbxProjectSection();
                for (const key in pbxProject) {
                    if (pbxProject[key].isa === 'PBXProject' && pbxProject[key].attributes) {
                        const defaultCordovaObjectVersion = 52;
                        const currentObjectVersion = parseInt(project.hash.project.objectVersion || defaultCordovaObjectVersion.toString());
                        if (currentObjectVersion > defaultCordovaObjectVersion) {
                            console.log(`Downgrading objectVersion from ${currentObjectVersion} to ${defaultCordovaObjectVersion} for CocoaPods compatibility`);
                            project.hash.project.objectVersion = defaultCordovaObjectVersion.toString();
                        }
                        break;
                    }
                }
                
                // Get iOS target configurations
                const pbxproj = project.pbxProjectSection();
                const targets = project.pbxNativeTargetSection();
                
                // Find iOS app target and watchOS target UUIDs
                let iosTargetUuid = null;
                let watchTargetUuid = null;
                
                for (const uuid in targets) {
                    if (targets[uuid].name === `"${cordovaAppXcodeProjectName}"`) {
                        iosTargetUuid = uuid;
                    } else if (targets[uuid].name === `"${watchAppTargetName}"`) {
                        watchTargetUuid = uuid;
                    }
                }
                
                if (!iosTargetUuid) {
                    const error = `iOS target not found: ${cordovaAppXcodeProjectName}`
                    console.error(error);
                    return reject(new Error(error));
                }
                
                console.log('iOS target UUID:', iosTargetUuid);
                
                // Get all Swift files in the watch app directory (needed whether creating new target or updating existing)
                const watchSwiftFiles = getSwiftFiles(watchDestPath);
                console.log(`Found ${watchSwiftFiles.length} Swift files in watch app`);
                
                // Add watch target if it doesn't exist
                if (!watchTargetUuid) {
                    console.log('Adding watchOS target to Xcode project...');
                    
                    // Create UUIDs for watch app target components
                    watchTargetUuid = project.generateUuid();
                    const watchProductUuid = project.generateUuid();
                    const watchGroupUuid = project.generateUuid();
                    const watchConfigListUuid = project.generateUuid();
                    const watchDebugConfigUuid = project.generateUuid();
                    const watchReleaseConfigUuid = project.generateUuid();
                    
                    console.log('Watch target UUID:', watchTargetUuid);
                    
                    // Add product reference to PBXFileReference
                    project.hash.project.objects.PBXFileReference = 
                        project.hash.project.objects.PBXFileReference || {};
                    
                    project.hash.project.objects.PBXFileReference[watchProductUuid] = {
                        isa: 'PBXFileReference',
                        explicitFileType: 'wrapper.application',
                        includeInIndex: '0',
                        path: `"${watchAppTargetName}.app"`,
                        sourceTree: 'BUILT_PRODUCTS_DIR'
                    };
                    
                    // Add product to Products group
                    const productsGroup = project.pbxGroupByName('Products');
                    if (productsGroup) {
                        productsGroup.children.push({
                            value: watchProductUuid,
                            comment: `${watchAppTargetName}.app`
                        });
                    }
                    
                    // Get all Swift files in the watch app directory
                    const watchSwiftFiles = getSwiftFiles(watchDestPath);
                    console.log(`Found ${watchSwiftFiles.length} Swift files in watch app`);
                    
                    // Create PBXGroup for watch app with explicit file references
                    project.hash.project.objects.PBXGroup = 
                        project.hash.project.objects.PBXGroup || {};
                    
                    const watchGroupChildren = [];
                    const watchFileRefs = {};
                    
                    // Add Swift source files as file references
                    for (const swiftFile of watchSwiftFiles) {
                        const fileName = path.basename(swiftFile);
                        const fileUuid = project.generateUuid();
                        
                        // Create file reference
                        project.hash.project.objects.PBXFileReference[fileUuid] = {
                            isa: 'PBXFileReference',
                            lastKnownFileType: 'sourcecode.swift',
                            path: fileName,
                            sourceTree: '"<group>"'
                        };
                        
                        // Add to group children
                        watchGroupChildren.push({
                            value: fileUuid,
                            comment: fileName
                        });
                        
                        // Store for build phase
                        watchFileRefs[fileName] = fileUuid;
                    }
                    
                    // Add Assets.xcassets if it exists
                    const assetsPath = path.join(watchDestPath, 'Assets.xcassets');
                    let assetsFileUuid = null;
                    if (fs.existsSync(assetsPath)) {
                        assetsFileUuid = project.generateUuid();
                        
                        project.hash.project.objects.PBXFileReference[assetsFileUuid] = {
                            isa: 'PBXFileReference',
                            lastKnownFileType: 'folder.assetcatalog',
                            path: 'Assets.xcassets',
                            sourceTree: '"<group>"'
                        };
                        
                        watchGroupChildren.push({
                            value: assetsFileUuid,
                            comment: 'Assets.xcassets'
                        });
                    }
                    
                    // Create the watch app group
                    project.hash.project.objects.PBXGroup[watchGroupUuid] = {
                        isa: 'PBXGroup',
                        children: watchGroupChildren,
                        path: `"${watchAppTargetName}"`,
                        sourceTree: '"<group>"'
                    };
                    
                    // Add watch app folder to main group
                    // The main group is the root project group - must get it from PBXProject section
                    const pbxProjectForMainGroup = project.pbxProjectSection();
                    let mainGroupUuid = null;
                    for (const key in pbxProjectForMainGroup) {
                        if (pbxProjectForMainGroup[key].isa === 'PBXProject') {
                            mainGroupUuid = pbxProjectForMainGroup[key].mainGroup;
                            break;
                        }
                    }
                    
                    const groups = project.hash.project.objects.PBXGroup;
                    
                    if (mainGroupUuid && groups[mainGroupUuid]) {
                        // Check if already present
                        const alreadyPresent = groups[mainGroupUuid].children.some(child => 
                            child.value === watchGroupUuid || child.comment === watchAppTargetName
                        );
                        
                        if (!alreadyPresent) {
                            groups[mainGroupUuid].children.push({
                                value: watchGroupUuid,
                                comment: watchAppTargetName
                            });
                        }
                    }
                    
                    // Create build configurations for watch target
                    project.hash.project.objects.XCBuildConfiguration = 
                        project.hash.project.objects.XCBuildConfiguration || {};
                    
                    // Debug configuration
                    project.hash.project.objects.XCBuildConfiguration[watchDebugConfigUuid] = {
                        isa: 'XCBuildConfiguration',
                        buildSettings: {
                            ASSETCATALOG_COMPILER_APPICON_NAME: 'AppIcon',
                            ASSETCATALOG_COMPILER_GLOBAL_ACCENT_COLOR_NAME: 'AccentColor',
                            CODE_SIGN_STYLE: 'Automatic',
                            CURRENT_PROJECT_VERSION: '1',
                            ENABLE_PREVIEWS: 'YES',
                            GENERATE_INFOPLIST_FILE: 'YES',
                            INFOPLIST_KEY_CFBundleDisplayName: `"${watchXcodeProjectName}"`,
                            INFOPLIST_KEY_UISupportedInterfaceOrientations: '"UIInterfaceOrientationPortrait UIInterfaceOrientationPortraitUpsideDown"',
                            INFOPLIST_KEY_WKCompanionAppBundleIdentifier: iOSAppBundleId,
                            LD_RUNPATH_SEARCH_PATHS: [
                                '"$(inherited)"',
                                '"@executable_path/Frameworks"'
                            ],
                            MARKETING_VERSION: '1.0',
                            PRODUCT_BUNDLE_IDENTIFIER: watchAppBundleId,
                            PRODUCT_NAME: `"$(TARGET_NAME)"`,
                            SDKROOT: 'watchos',
                            SKIP_INSTALL: 'YES',
                            SWIFT_ACTIVE_COMPILATION_CONDITIONS: '"DEBUG $(inherited)"',
                            SWIFT_EMIT_LOC_STRINGS: 'YES',
                            SWIFT_OBJC_BRIDGING_HEADER: '""',
                            SWIFT_OPTIMIZATION_LEVEL: '"-Onone"',
                            SWIFT_VERSION: '5.0',
                            TARGETED_DEVICE_FAMILY: '4'
                        },
                        name: 'Debug'
                    };
                    
                    // Release configuration
                    project.hash.project.objects.XCBuildConfiguration[watchReleaseConfigUuid] = {
                        isa: 'XCBuildConfiguration',
                        buildSettings: {
                            ASSETCATALOG_COMPILER_APPICON_NAME: 'AppIcon',
                            ASSETCATALOG_COMPILER_GLOBAL_ACCENT_COLOR_NAME: 'AccentColor',
                            CODE_SIGN_STYLE: 'Automatic',
                            CURRENT_PROJECT_VERSION: '1',
                            ENABLE_PREVIEWS: 'YES',
                            GENERATE_INFOPLIST_FILE: 'YES',
                            INFOPLIST_KEY_CFBundleDisplayName: `"${watchXcodeProjectName}"`,
                            INFOPLIST_KEY_UISupportedInterfaceOrientations: '"UIInterfaceOrientationPortrait UIInterfaceOrientationPortraitUpsideDown"',
                            INFOPLIST_KEY_WKCompanionAppBundleIdentifier: iOSAppBundleId,
                            LD_RUNPATH_SEARCH_PATHS: [
                                '"$(inherited)"',
                                '"@executable_path/Frameworks"'
                            ],
                            MARKETING_VERSION: '1.0',
                            PRODUCT_BUNDLE_IDENTIFIER: watchAppBundleId,
                            PRODUCT_NAME: `"$(TARGET_NAME)"`,
                            SDKROOT: 'watchos',
                            SKIP_INSTALL: 'YES',
                            SWIFT_COMPILATION_MODE: 'wholemodule',
                            SWIFT_EMIT_LOC_STRINGS: 'YES',
                            SWIFT_OBJC_BRIDGING_HEADER: '""',
                            SWIFT_VERSION: '5.0',
                            TARGETED_DEVICE_FAMILY: '4',
                            VALIDATE_PRODUCT: 'YES'
                        },
                        name: 'Release'
                    };
                    
                    // Create configuration list
                    project.hash.project.objects.XCConfigurationList = 
                        project.hash.project.objects.XCConfigurationList || {};
                    
                    project.hash.project.objects.XCConfigurationList[watchConfigListUuid] = {
                        isa: 'XCConfigurationList',
                        buildConfigurations: [
                            {
                                value: watchDebugConfigUuid,
                                comment: 'Debug'
                            },
                            {
                                value: watchReleaseConfigUuid,
                                comment: 'Release'
                            }
                        ],
                        defaultConfigurationIsVisible: '0',
                        defaultConfigurationName: 'Release'
                    };
                    
                    // Create build phases
                    const watchSourcesBuildPhaseUuid = project.generateUuid();
                    const watchFrameworksBuildPhaseUuid = project.generateUuid();
                    const watchResourcesBuildPhaseUuid = project.generateUuid();
                    
                    // Create build files for sources
                    const sourcesBuildFiles = [];
                    for (const fileName in watchFileRefs) {
                        const buildFileUuid = project.generateUuid();
                        
                        project.hash.project.objects.PBXBuildFile = 
                            project.hash.project.objects.PBXBuildFile || {};
                        
                        project.hash.project.objects.PBXBuildFile[buildFileUuid] = {
                            isa: 'PBXBuildFile',
                            fileRef: watchFileRefs[fileName]
                        };
                        
                        sourcesBuildFiles.push({
                            value: buildFileUuid,
                            comment: `${fileName} in Sources`
                        });
                    }
                    
                    // Create build file for Assets.xcassets
                    const resourcesBuildFiles = [];
                    if (assetsFileUuid) {
                        const assetsBuildFileUuid = project.generateUuid();
                        
                        project.hash.project.objects.PBXBuildFile[assetsBuildFileUuid] = {
                            isa: 'PBXBuildFile',
                            fileRef: assetsFileUuid
                        };
                        
                        resourcesBuildFiles.push({
                            value: assetsBuildFileUuid,
                            comment: 'Assets.xcassets in Resources'
                        });
                    }
                    
                    // Create Sources build phase
                    project.hash.project.objects.PBXSourcesBuildPhase = 
                        project.hash.project.objects.PBXSourcesBuildPhase || {};
                    
                    project.hash.project.objects.PBXSourcesBuildPhase[watchSourcesBuildPhaseUuid] = {
                        isa: 'PBXSourcesBuildPhase',
                        buildActionMask: '2147483647',
                        files: sourcesBuildFiles,
                        runOnlyForDeploymentPostprocessing: '0'
                    };
                    
                    // Create Frameworks build phase (empty but required)
                    project.hash.project.objects.PBXFrameworksBuildPhase = 
                        project.hash.project.objects.PBXFrameworksBuildPhase || {};
                    
                    project.hash.project.objects.PBXFrameworksBuildPhase[watchFrameworksBuildPhaseUuid] = {
                        isa: 'PBXFrameworksBuildPhase',
                        buildActionMask: '2147483647',
                        files: [],
                        runOnlyForDeploymentPostprocessing: '0'
                    };
                    
                    // Create Resources build phase
                    project.hash.project.objects.PBXResourcesBuildPhase = 
                        project.hash.project.objects.PBXResourcesBuildPhase || {};
                    
                    project.hash.project.objects.PBXResourcesBuildPhase[watchResourcesBuildPhaseUuid] = {
                        isa: 'PBXResourcesBuildPhase',
                        buildActionMask: '2147483647',
                        files: resourcesBuildFiles,
                        runOnlyForDeploymentPostprocessing: '0'
                    };
                    
                    // Create native target with build phases
                    project.hash.project.objects.PBXNativeTarget = 
                        project.hash.project.objects.PBXNativeTarget || {};
                    
                    project.hash.project.objects.PBXNativeTarget[watchTargetUuid] = {
                        isa: 'PBXNativeTarget',
                        buildConfigurationList: watchConfigListUuid,
                        buildPhases: [
                            {
                                value: watchSourcesBuildPhaseUuid,
                                comment: 'Sources'
                            },
                            {
                                value: watchFrameworksBuildPhaseUuid,
                                comment: 'Frameworks'
                            },
                            {
                                value: watchResourcesBuildPhaseUuid,
                                comment: 'Resources'
                            }
                        ],
                        buildRules: [],
                        dependencies: [],
                        name: `"${watchAppTargetName}"`,
                        productName: `"${watchAppTargetName}"`,
                        productReference: watchProductUuid,
                        productType: '"com.apple.product-type.application"'
                    };
                    
                    // Add target to project targets list
                    const pbxProject = project.pbxProjectSection();
                    for (const key in pbxProject) {
                        if (pbxProject[key].isa === 'PBXProject') {
                            pbxProject[key].targets = pbxProject[key].targets || [];
                            pbxProject[key].targets.push({
                                value: watchTargetUuid,
                                comment: watchAppTargetName
                            });
                            break;
                        }
                    }
                    
                    // Add "Embed Watch Content" build phase to iOS target
                    console.log('Adding "Embed Watch Content" build phase to iOS target...');
                    const iosTarget = targets[iosTargetUuid];
                    
                    // Check if embed phase already exists
                    const embedPhaseExists = iosTarget.buildPhases && iosTarget.buildPhases.some(phase => {
                        const phaseObj = project.hash.project.objects.PBXCopyFilesBuildPhase && 
                                        project.hash.project.objects.PBXCopyFilesBuildPhase[phase.value];
                        return phaseObj && phaseObj.name === '"Embed Watch Content"';
                    });
                    
                    if (!embedPhaseExists) {
                        const embedPhaseUuid = project.generateUuid();
                        const embedFileUuid = project.generateUuid();
                        
                        // Create copy files build phase
                        project.hash.project.objects.PBXCopyFilesBuildPhase = 
                            project.hash.project.objects.PBXCopyFilesBuildPhase || {};
                        
                        project.hash.project.objects.PBXCopyFilesBuildPhase[embedPhaseUuid] = {
                            isa: 'PBXCopyFilesBuildPhase',
                            buildActionMask: '2147483647',
                            dstPath: '"$(CONTENTS_FOLDER_PATH)/Watch"',
                            dstSubfolderSpec: '16',
                            files: [
                                {
                                    value: embedFileUuid,
                                    comment: `${watchAppTargetName}.app in Embed Watch Content`
                                }
                            ],
                            name: '"Embed Watch Content"',
                            runOnlyForDeploymentPostprocessing: '0'
                        };
                        
                        // Create build file reference
                        project.hash.project.objects.PBXBuildFile = 
                            project.hash.project.objects.PBXBuildFile || {};
                        
                        project.hash.project.objects.PBXBuildFile[embedFileUuid] = {
                            isa: 'PBXBuildFile',
                            fileRef: watchProductUuid,
                            settings: {
                                ATTRIBUTES: ['RemoveHeadersOnCopy']
                            }
                        };
                        
                        // Add to iOS target build phases
                        iosTarget.buildPhases = iosTarget.buildPhases || [];
                        iosTarget.buildPhases.push({
                            value: embedPhaseUuid,
                            comment: 'Embed Watch Content'
                        });
                        
                        console.log('Embed Watch Content build phase added');
                    }
                    
                    // Add target dependency
                    console.log('Adding target dependency...');
                    const dependencyExists = iosTarget.dependencies && iosTarget.dependencies.some(dep => {
                        const depObj = project.hash.project.objects.PBXTargetDependency && 
                                      project.hash.project.objects.PBXTargetDependency[dep.value];
                        return depObj && depObj.target === watchTargetUuid;
                    });
                    
                    if (!dependencyExists) {
                        const targetDependencyUuid = project.generateUuid();
                        const containerItemProxyUuid = project.generateUuid();
                        
                        // Create container item proxy
                        project.hash.project.objects.PBXContainerItemProxy = 
                            project.hash.project.objects.PBXContainerItemProxy || {};
                        
                        project.hash.project.objects.PBXContainerItemProxy[containerItemProxyUuid] = {
                            isa: 'PBXContainerItemProxy',
                            containerPortal: project.hash.project.rootObject,
                            proxyType: '1',
                            remoteGlobalIDString: watchTargetUuid,
                            remoteInfo: `"${watchAppTargetName}"`
                        };
                        
                        // Create target dependency
                        project.hash.project.objects.PBXTargetDependency = 
                            project.hash.project.objects.PBXTargetDependency || {};
                        
                        project.hash.project.objects.PBXTargetDependency[targetDependencyUuid] = {
                            isa: 'PBXTargetDependency',
                            target: watchTargetUuid,
                            targetProxy: containerItemProxyUuid
                        };
                        
                        // Add to iOS target dependencies
                        iosTarget.dependencies = iosTarget.dependencies || [];
                        iosTarget.dependencies.push({
                            value: targetDependencyUuid,
                            comment: `PBXTargetDependency`
                        });
                        
                        console.log('Target dependency added');
                    }
                } else {
                    console.log('Watch target UUID:', watchTargetUuid);
                }
                
                // Update iOS target build settings to add search paths
                const buildConfigs = project.pbxXCBuildConfigurationSection();
                
                for (const configUuid in buildConfigs) {
                    const config = buildConfigs[configUuid];
                    if (!config.buildSettings) continue;
                    
                    // Check if this is an iOS target config (has PRODUCT_BUNDLE_IDENTIFIER matching iOS app)
                    const isIosConfig = config.buildSettings.PRODUCT_BUNDLE_IDENTIFIER === iOSAppBundleId;
                    
                    if (isIosConfig) {
                        console.log('Updating iOS config:', config.name);
                        
                        // Add FRAMEWORK_SEARCH_PATHS
                        config.buildSettings.FRAMEWORK_SEARCH_PATHS = [
                            '"$(inherited)"',
                            '"$(PROJECT_DIR)/CordovaLib/build/$(CONFIGURATION)$(EFFECTIVE_PLATFORM_NAME)"'
                        ];
                        
                        // Add HEADER_SEARCH_PATHS
                        config.buildSettings.HEADER_SEARCH_PATHS = [
                            '"$(inherited)"',
                            '"$(OBJROOT)/UninstalledProducts/$(PLATFORM_NAME)/include"',
                            '"$(PROJECT_DIR)/CordovaLib/include"'
                        ];
                    }
                }
                
                console.log('Writing modified project file...');
                fs.writeFileSync(projectPath, project.writeSync());
                console.log('Project file written successfully.');
                resolve();
            });
        });
        
        console.log('Watch app embedding configuration completed successfully!');

    } catch (error) {
        console.error('Error embedding watch app:', error);
        throw error;
    }
}

function getSwiftFiles(dir) {
    const files = [];
    
    function traverse(currentPath) {
        const items = fs.readdirSync(currentPath);
        
        for (const item of items) {
            const fullPath = path.join(currentPath, item);
            const stat = fs.statSync(fullPath);
            
            if (stat.isDirectory()) {
                traverse(fullPath);
            } else if (item.endsWith('.swift')) {
                files.push(fullPath);
            }
        }
    }
    
    traverse(dir);
    return files;
}

// Export for Cordova hook usage
module.exports = function(context) {
    return embedWatchApp(context);
};

// Allow direct execution for debugging
if (require.main === module) {
    console.log('Running in debug mode with mock context...');
    const mockContext = getMockContext();
    embedWatchApp(mockContext)
        .then(() => {
            console.log('Hook completed successfully');
            process.exit(0);
        })
        .catch((err) => {
            console.error('Hook failed:', err);
            process.exit(1);
        });
}